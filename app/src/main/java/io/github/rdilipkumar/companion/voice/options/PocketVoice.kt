package io.github.rdilipkumar.companion.voice.options

import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsPocketModelConfig
import com.k2fsa.sherpa.onnx.WaveReader
import io.github.rdilipkumar.companion.models.SpeechCatalog
import java.io.File

private const val TAG = "Companion"
private const val THREADS = 2  // keeps up while E4B writes; 3 was no better (bench/results/tts-llm-*)
private const val STEPS = 2

// A safety cap: Pocket decides for itself when a sentence is over, and sometimes runs on (its limit is
// 500 frames, 40 s). Frames are 80 ms and speech is about 70 ms a character, so this is plenty.
private const val BASE_FRAMES = 25
private const val FRAMES_PER_CHAR = 2

/**
 * Pocket only knows where to stop from a full stop: given "Okay," it took 17 s and ran on, because a
 * comma says more is coming. Supertonic doesn't need this, and sounds better without it: a full stop
 * after every clause makes the tone drop each time, like reciting.
 */
internal fun endWithFullStop(text: String): String {
  val body = text.trimEnd(',', ';', ':', '-', ' ')
  return if (body.isEmpty() || body.last() in ".!?…\"')”’") body else "$body."
}

/** Voice option: Pocket TTS copying the Bria clip. To remove it, delete this file and its line in [VoiceOptions.all]. */
object PocketVoice : VoiceOption {
  override val id = "pocket-bria"
  override val name = "Bria (Pocket)"
  override val description =
    "A warm, natural voice. It can't make real sighs or laughs, so its feeling comes only from pacing."
  override val canMakeRealSounds = false
  override val partId = SpeechCatalog.POCKET.id

  override fun activate(speechRoot: File): VoiceEngine = PocketEngine(File(speechRoot, SpeechCatalog.POCKET.installedAs))
}

private class PocketEngine(dir: File) : VoiceEngine {
  private val tts = OfflineTts(
    config = OfflineTtsConfig(
      model = OfflineTtsModelConfig(
        pocket = OfflineTtsPocketModelConfig(
          lmFlow = File(dir, "lm_flow.int8.onnx").path,
          lmMain = File(dir, "lm_main.int8.onnx").path,
          encoder = File(dir, "encoder.onnx").path,
          decoder = File(dir, "decoder.int8.onnx").path,
          textConditioner = File(dir, "text_conditioner.onnx").path,
          vocabJson = File(dir, "vocab.json").path,
          tokenScoresJson = File(dir, "token_scores.json").path,
        ),
        numThreads = THREADS,
      ),
    ),
  )
  private val clip = WaveReader.readWave(File(dir, "test_wavs/bria.wav").path)

  override val sampleRate = tts.sampleRate()

  private fun config(text: String) = GenerationConfig(
    referenceAudio = clip.samples,
    referenceSampleRate = clip.sampleRate,
    numSteps = STEPS,
    extra = mapOf("max_frames" to (BASE_FRAMES + text.length * FRAMES_PER_CHAR).toString()),
  )

  // Reading the voice clip takes about 2 s the first time only.
  override fun warmUp() {
    val startMs = System.currentTimeMillis()
    tts.generateWithConfig("Okay.", config("Okay."))
    Log.i(TAG, "Pocket voice warmed up in ${System.currentTimeMillis() - startMs} ms")
  }

  override fun make(text: String, onChunk: (FloatArray) -> Boolean) {
    val sentence = endWithFullStop(text)
    tts.generateWithConfigAndCallback(sentence, config(sentence), AudioChunkCallback { samples -> if (onChunk(samples)) 1 else 0 })
  }

  override fun release() = tts.release()
}
