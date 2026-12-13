package io.github.rdilipkumar.companion.voice

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.ToneGenerator
import android.media.audiofx.AcousticEchoCanceler
import android.util.Log
import com.k2fsa.sherpa.onnx.WaveReader
import io.github.rdilipkumar.companion.agent.BrainState
import io.github.rdilipkumar.companion.agent.Conversation
import io.github.rdilipkumar.companion.models.LoadStops
import io.github.rdilipkumar.companion.models.ModelStore
import io.github.rdilipkumar.companion.models.SpeechCatalog
import io.github.rdilipkumar.companion.settings.AppSettings
import io.github.rdilipkumar.companion.voice.options.CustomSpeechModels
import io.github.rdilipkumar.companion.voice.options.ListenOptions
import io.github.rdilipkumar.companion.voice.options.Listener
import io.github.rdilipkumar.companion.voice.options.VoiceOptions
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue
import kotlin.concurrent.thread
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "Companion"
private const val LISTEN_AFTER_WAKE_WORD_MS = 6_000L
private const val FOLLOW_UP_MS = 8_000L  // after a reply you can just keep talking
private const val BARGE_IN_MS = 300L     // on top of the VAD's own 250 ms, so a cough doesn't stop the reply
private const val WAKE_WORD_LOOKBACK_MS = 2_500L

sealed interface VoiceStatus {
  data object Off : VoiceStatus
  data object Preparing : VoiceStatus
  data object WaitingForWakeWord : VoiceStatus
  data object Listening : VoiceStatus
  data object Thinking : VoiceStatus
  data object Speaking : VoiceStatus
  data class Failed(val message: String) : VoiceStatus
}

/**
 * The hands-free loop: wake word, then speech to text, then the model, then the voice, then a short
 * window to keep talking. One thread owns the mic, wake word and VAD; the slower steps run in coroutines.
 */
class VoiceLoop(
  private val context: Context,
  private val conversation: Conversation,
  private val settings: AppSettings,
  private val scope: CoroutineScope,
) {
  private enum class Phase { WAKE_WORD, LISTENING, TRANSCRIBING, REPLYING }

  private class Parts(
    val wakeWord: WakeWordDetector,
    val voiceDetector: VoiceDetector,
    val speechToText: Listener,
    val speaker: Speaker,
  ) {
    fun release() {
      speaker.release()
      speechToText.release()
      voiceDetector.release()
      wakeWord.release()
    }
  }

  private val store: ModelStore = conversation.store
  val speechRoot = File(requireNotNull(context.getExternalFilesDir(null)), "speech").apply { mkdirs() }

  private val _status = MutableStateFlow<VoiceStatus>(VoiceStatus.Off)
  val status: StateFlow<VoiceStatus> = _status.asStateFlow()

  private var startJob: Job? = null
  private var stopJob: Job? = null
  private var micThread: Thread? = null
  private var parts: Parts? = null
  @Volatile private var running = false
  @Volatile private var phase = Phase.WAKE_WORD
  @Volatile private var listenUntilMs = 0L
  @Volatile private var resetDetectorRequested = false
  @Volatile private var replyJob: Job? = null
  private var speechDuringReplyMs = 0L
  private val recentFrames = ArrayDeque<FloatArray>()
  private var speechIncludesWakeWord = false

  // Test audio from adb, heard in place of the mic.
  private val testFrames = ConcurrentLinkedQueue<FloatArray>()
  var testSilenceMic = false
  var testMute = false
    set(value) {
      field = value
      parts?.speaker?.muted = value
    }

  private val tone by lazy { ToneGenerator(AudioManager.STREAM_MUSIC, 60) }

  fun start() {
    if (running || startJob?.isActive == true) return
    _status.value = VoiceStatus.Preparing
    startJob = null
    startJob = scope.launch(Dispatchers.Default) {
      try {
        stopJob?.join()
        _status.value = VoiceStatus.Preparing
        val stop = store.takeSpeechLoadStop()
        if (stop != null && stop.blocksAutoLoad) {
          fail((LoadStops.message(stop, "a speech model") ?: "Voice didn't start last time.") + " Voice stayed off; tap Listen to try again.")
          return@launch
        }
        val voiceOption = VoiceOptions.byId(settings.voiceId.value)
        val listenOption = ListenOptions.byId(settings.listenId.value)
        val ownWake = CustomSpeechModels.inSlot(SpeechSlot.WAKE_WORD).firstOrNull { it.id == settings.wakeModelId.value }
        val ownDetector = CustomSpeechModels.inSlot(SpeechSlot.DETECTOR).firstOrNull { it.id == settings.detectorModelId.value }
        val needed = listOfNotNull(
          SpeechCatalog.WAKE_WORD.takeIf { ownWake == null },
          SpeechCatalog.VOICE_DETECTOR.takeIf { ownDetector == null },
          SpeechCatalog.byIdOrNull(voiceOption.partId),
          SpeechCatalog.byIdOrNull(listenOption.partId),
        )
        val missing = needed.filter { !it.isInstalled(speechRoot) }
        if (missing.isNotEmpty()) {
          fail("Needs these first: ${missing.joinToString { it.displayName }}. Get them in Models.")
          return@launch
        }
        val wakeFiles = wakeModelFiles()
        val phrase = settings.wakePhrase.value
        val keywords = settings.calibratedWakeKeywords() ?: WakeTokens.keywordsLine(phrase, WakeTokens.read(wakeFiles.tokens))
        if (keywords == null) {
          fail("\"$phrase\" can't be spelt with this wake model's sounds. Pick another phrase in Models, under Wake word.")
          return@launch
        }
        val brain = conversation.brain.first { it !is BrainState.Loading }
        if (brain !is BrainState.Ready) {
          fail("Choose a model in Models first.")
          return@launch
        }
        val startMs = System.currentTimeMillis()
        store.beginSpeechLoad()
        val loaded = Parts(
          wakeWord = WakeWordDetector(wakeFiles, keywords, File(context.filesDir, "keywords.txt")),
          voiceDetector = VoiceDetector(ownDetector?.let { CustomSpeechModels.onnx(it.folder) } ?: File(speechRoot, SpeechCatalog.VOICE_DETECTOR.installedAs)),
          speechToText = listenOption.activate(speechRoot),
          speaker = Speaker(context, voiceOption.activate(speechRoot), settings.pacingOn.value, settings.realSoundsActive),
        )
        loaded.speaker.warmUp()
        store.endSpeechLoad()
        loaded.speaker.muted = testMute
        Log.i(TAG, "Speech models loaded in ${System.currentTimeMillis() - startMs} ms (voice ${voiceOption.id}, listening ${listenOption.id}, pacing ${settings.pacingOn.value}, sounds ${settings.realSoundsActive})")
        parts = loaded
        running = true
        enterWakeWord()
        micThread = thread(name = "mic") {
          try {
            runMic(loaded)
          } catch (e: Exception) {
            // A thread's uncaught error would close the whole app.
            Log.e(TAG, "The mic loop broke", e)
            stop(failure = "The mic stopped working: ${e.message ?: e.javaClass.simpleName}. Tap Listen to try again.")
          }
        }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        // The speech library reports bad files by throwing from its constructors.
        store.endSpeechLoad()
        Log.e(TAG, "Could not start voice", e)
        fail("Could not start voice: ${e.message}")
      }
    }
  }

  private fun fail(message: String) {
    Log.e(TAG, message)
    _status.value = VoiceStatus.Failed(message)
  }

  /** Stops listening; with [failure], says why instead of just Off. */
  fun stop(failure: String? = null) {
    startJob?.cancel()
    running = false
    stopJob = scope.launch(Dispatchers.Default) {
      startJob?.join()
      replyJob?.cancelAndJoin()  // it may be using the models about to be freed
      micThread?.join(2000)
      micThread = null
      parts?.release()
      parts = null
      _status.value = failure?.let(VoiceStatus::Failed) ?: VoiceStatus.Off
    }
  }

  /** A choice changed in Settings: load the new one, if it's listening right now. */
  /** Records [ms] of the mic for wake-phrase tuning. Voice has to be off. */
  @SuppressLint("MissingPermission")
  suspend fun recordClip(ms: Int): FloatArray = withContext(Dispatchers.IO) {
    check(!running) { "Stop Listen before recording" }
    check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) { "The app isn't allowed to use the mic" }
    val samples = MIC_SAMPLE_RATE * ms / 1000
    val minBytes = AudioRecord.getMinBufferSize(MIC_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    val record = AudioRecord(
      MediaRecorder.AudioSource.VOICE_COMMUNICATION,
      MIC_SAMPLE_RATE,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
      maxOf(minBytes, samples * 2),
    )
    val shorts = ShortArray(samples)
    try {
      record.startRecording()
      var read = 0
      while (read < samples) {
        val got = record.read(shorts, read, samples - read)
        check(got >= 0) { "The mic stopped (code $got)" }
        read += got
      }
    } finally {
      record.stop()
      record.release()
    }
    FloatArray(samples) { shorts[it] / 32768f }
  }

  /**
   * Tunes the wake phrase on [clips] of the user saying it: the typed spelling plus how the listening model heard
   * each clip, each at the strictest sensitivity that still catches the user.
   */
  suspend fun calibrateWake(clips: List<FloatArray>): WakeCalibration.Result = withContext(Dispatchers.Default) {
    val files = wakeModelFiles()
    val tokens = WakeTokens.read(files.tokens)
    val words = settings.wakePhrase.value.split(Regex("\\s+")).size
    // A recording may run on past the phrase ("Hey Jarvis, are you there?"), so only its first words count.
    val candidates = listOfNotNull(WakeTokens.split(settings.wakePhrase.value, tokens)) +
      heardAs(clips).mapNotNull { heard ->
        WakeTokens.split(heard.split(Regex("[^A-Za-z0-9']+")).filter { it.isNotEmpty() }.take(words).joinToString(" "), tokens)
      }
    Log.i(TAG, "Wake calibration spellings: ${candidates.map { it.joinToString(" ") }.distinct()}")
    WakeCalibration(files, context.cacheDir).run(clips, candidates)
  }

  /** What the listening model writes for each clip, or nothing when it isn't downloaded or fails. */
  private fun heardAs(clips: List<FloatArray>): List<String> {
    val option = ListenOptions.byId(settings.listenId.value)
    if (SpeechCatalog.byIdOrNull(option.partId)?.isInstalled(speechRoot) == false) return emptyList()
    return try {
      val listener = option.activate(speechRoot)
      try {
        clips.map { listener.transcribe(it) }.also { Log.i(TAG, "Wake calibration heard: $it") }
      } finally {
        listener.release()
      }
    } catch (e: Exception) {
      // The speech library reports bad files by throwing from its constructors.
      Log.w(TAG, "Couldn't transcribe the wake recordings", e)
      emptyList()
    }
  }

  /** The chosen wake-word model's files: the user's own, or the built-in one. */
  fun wakeModelFiles(): WakeModelFiles {
    val own = CustomSpeechModels.inSlot(SpeechSlot.WAKE_WORD).firstOrNull { it.id == settings.wakeModelId.value }
    return own?.let {
      WakeModelFiles(
        CustomSpeechModels.onnx(it.folder, "encoder"),
        CustomSpeechModels.onnx(it.folder, "decoder"),
        CustomSpeechModels.onnx(it.folder, "joiner"),
        File(it.folder, "tokens.txt"),
        modelType = "",
      )
    } ?: WakeModelFiles.builtIn(File(speechRoot, SpeechCatalog.WAKE_WORD.installedAs))
  }

  fun restartIfOn() {
    if (running || startJob?.isActive == true) {
      stop()
      start()
    }
  }

  /** Plays a 16 kHz mono wav file into the loop as if it came from the mic. */
  fun feedTestAudio(path: String) {
    val samples = WaveReader.readWave(path).samples
    var i = 0
    while (i + MIC_FRAME_SAMPLES <= samples.size) {
      testFrames.add(samples.copyOfRange(i, i + MIC_FRAME_SAMPLES))
      i += MIC_FRAME_SAMPLES
    }
    Log.i(TAG, "Test audio queued: $path, ${samples.size / MIC_SAMPLE_RATE} s")
  }

  @SuppressLint("MissingPermission")  // the service only starts after the permission is granted
  private fun runMic(parts: Parts) {
    check(context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    val minBytes = AudioRecord.getMinBufferSize(MIC_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
    val record = AudioRecord(
      MediaRecorder.AudioSource.VOICE_COMMUNICATION,
      MIC_SAMPLE_RATE,
      AudioFormat.CHANNEL_IN_MONO,
      AudioFormat.ENCODING_PCM_16BIT,
      maxOf(minBytes, MIC_FRAME_SAMPLES * 2 * 8),
    )
    val echoCanceler = if (AcousticEchoCanceler.isAvailable()) AcousticEchoCanceler.create(record.audioSessionId) else null
    echoCanceler?.enabled = true
    Log.i(TAG, "Mic: echo canceler ${if (echoCanceler?.enabled == true) "on" else "not available"}")
    val shorts = ShortArray(MIC_FRAME_SAMPLES)
    val frame = FloatArray(MIC_FRAME_SAMPLES)
    val silence = FloatArray(MIC_FRAME_SAMPLES)
    try {
      record.startRecording()
      while (running) {
        val read = record.read(shorts, 0, MIC_FRAME_SAMPLES)  // blocks, which also paces test audio
        if (read != MIC_FRAME_SAMPLES) {
          if (read < 0) {
            fail("The mic stopped working (code $read).")
            return
          }
          continue
        }
        for (i in 0 until MIC_FRAME_SAMPLES) frame[i] = shorts[i] / 32768f
        // In a test only the test audio counts, so real talk in the room can't change the result.
        handleFrame(parts, testFrames.poll() ?: if (testSilenceMic) silence else frame)
      }
    } finally {
      record.stop()
      echoCanceler?.release()
      record.release()
    }
  }

  private fun handleFrame(parts: Parts, frame: FloatArray) {
    if (resetDetectorRequested) {
      resetDetectorRequested = false
      // If you've already started talking, keep it: a reset here cut off "Tell" from "Tell me a joke".
      if (!parts.voiceDetector.isHearingSpeech) parts.voiceDetector.reset()
      speechDuringReplyMs = 0
    }
    when (phase) {
      Phase.WAKE_WORD -> {
        recentFrames.addLast(frame.copyOf())
        if (recentFrames.size > WAKE_WORD_LOOKBACK_MS / FRAME_MS) recentFrames.removeFirst()
        if (parts.wakeWord.accept(frame)) {
          Log.i(TAG, "Wake word heard")
          tone.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
          // It's only recognized after it's been said, and you may have gone straight on to your
          // request. Listen again from before it so no words are lost, and remove it from the text.
          parts.voiceDetector.reset()
          recentFrames.forEach(parts.voiceDetector::accept)
          recentFrames.clear()
          speechIncludesWakeWord = true
          resetDetectorRequested = false
          listenUntilMs = System.currentTimeMillis() + LISTEN_AFTER_WAKE_WORD_MS
          phase = Phase.LISTENING
          _status.value = VoiceStatus.Listening
        }
      }
      Phase.LISTENING -> {
        parts.voiceDetector.accept(frame)
        val speech = parts.voiceDetector.takeSpeech()
        when {
          speech != null -> startReply(parts, speech)
          !parts.voiceDetector.isHearingSpeech && System.currentTimeMillis() > listenUntilMs -> enterWakeWord()
        }
      }
      Phase.TRANSCRIBING -> Unit
      Phase.REPLYING -> {
        parts.voiceDetector.accept(frame)
        while (parts.voiceDetector.takeSpeech() != null) {
          // Short sounds that didn't count as talking over the reply.
        }
        speechDuringReplyMs = if (parts.voiceDetector.isHearingSpeech) speechDuringReplyMs + FRAME_MS else 0
        if (speechDuringReplyMs >= BARGE_IN_MS) interrupt(parts)
      }
    }
  }

  private fun enterWakeWord() {
    speechIncludesWakeWord = false
    phase = Phase.WAKE_WORD
    _status.value = VoiceStatus.WaitingForWakeWord
  }

  private fun enterListening(forMs: Long) {
    resetDetectorRequested = true
    listenUntilMs = System.currentTimeMillis() + forMs
    phase = Phase.LISTENING
    _status.value = VoiceStatus.Listening
  }

  // You talked over the reply: stop it, and keep what you're saying (the VAD is still collecting it).
  private fun interrupt(parts: Parts) {
    Log.i(TAG, "Interrupted by talking")
    replyJob?.cancel()
    parts.speaker.stopNow()
    speechDuringReplyMs = 0
    listenUntilMs = System.currentTimeMillis() + FOLLOW_UP_MS
    phase = Phase.LISTENING
    _status.value = VoiceStatus.Listening
  }

  private fun startReply(parts: Parts, speech: FloatArray) {
    phase = Phase.TRANSCRIBING
    _status.value = VoiceStatus.Thinking
    val removeWakeWord = speechIncludesWakeWord
    speechIncludesWakeWord = false
    val endOfSpeechMs = System.currentTimeMillis() - (VoiceDetector.END_OF_SPEECH_SILENCE_SEC * 1000).toLong()
    conversation.stopTypedReply()
    replyJob = scope.launch(Dispatchers.Default) {
      try {
        reply(parts, speech, removeWakeWord, endOfSpeechMs)
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        Log.e(TAG, "The voice reply broke", e)
        stop(failure = "Voice stopped: ${e.message ?: e.javaClass.simpleName}. Tap Listen to try again.")
      } finally {
        // Stopped from outside (a model change, Stop): wait for the wake word again instead of staying in the reply.
        if (running && (phase == Phase.REPLYING || phase == Phase.TRANSCRIBING)) {
          parts.speaker.stopNow()
          enterWakeWord()
        }
      }
    }
  }

  private suspend fun reply(parts: Parts, speech: FloatArray, removeWakeWord: Boolean, endOfSpeechMs: Long) {
    val heard = parts.speechToText.transcribe(speech)
    val transcribedMs = System.currentTimeMillis()
    Log.i(TAG, "Heard (%.1f s of speech, text after %d ms): %s".format(speech.size / MIC_SAMPLE_RATE.toFloat(), transcribedMs - endOfSpeechMs, heard))
    val text = if (removeWakeWord) WakePhrase.remove(heard, settings.wakePhrase.value) else heard
    if (text.isEmpty()) {
      // Just the wake word so far, or only noise: keep listening for the request.
      enterListening(FOLLOW_UP_MS)
      return
    }
    resetDetectorRequested = true
    phase = Phase.REPLYING
    parts.speaker.onFirstAudio = {
      Log.i(TAG, "Latency: first audio ${System.currentTimeMillis() - endOfSpeechMs} ms after you stopped talking")
      parts.speaker.onFirstAudio = null
      _status.value = VoiceStatus.Speaking
    }
    val splitter = SentenceSplitter()
    conversation.ask(text, source = "voice") { answer -> splitter.add(answer).forEach(parts.speaker::say) }
    splitter.finish().forEach(parts.speaker::say)
    parts.speaker.awaitFinished()
    enterListening(FOLLOW_UP_MS)
  }

  private companion object {
    const val FRAME_MS = MIC_FRAME_SAMPLES * 1000L / MIC_SAMPLE_RATE
  }
}
