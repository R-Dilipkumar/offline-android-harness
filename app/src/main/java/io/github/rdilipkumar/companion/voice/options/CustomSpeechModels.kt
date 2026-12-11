package io.github.rdilipkumar.companion.voice.options

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsKokoroModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import io.github.rdilipkumar.companion.voice.SpeechSlot
import java.io.File

/** The kinds of sherpa-onnx model folders the app can use without knowing them in advance. */
enum class CustomSpeechKind(val label: String, val slot: SpeechSlot) {
  VITS("Piper or VITS voice", SpeechSlot.VOICE),
  KOKORO("Kokoro voice", SpeechSlot.VOICE),
  TRANSDUCER("Transducer listening model", SpeechSlot.LISTEN),
  WHISPER("Whisper listening model", SpeechSlot.LISTEN),
  SENSE_VOICE("SenseVoice listening model", SpeechSlot.LISTEN),
  WAKE_WORD("Wake-word model (zipformer keyword spotter)", SpeechSlot.WAKE_WORD),
  DETECTOR("Speech detector (Silero-style VAD)", SpeechSlot.DETECTOR),
}

/** A model folder the user added under speech/custom. */
data class CustomSpeechModel(val folder: File, val kind: CustomSpeechKind) {
  val name: String get() = folder.name
  val id: String get() = "custom:${folder.name}"
}

/**
 * Voice and listening models the user adds themselves, as sherpa-onnx model folders. Each one found
 * becomes a choice under Voice or Listening, next to the built-in ones.
 */
object CustomSpeechModels {
  const val FOLDER = "custom"
  const val PART_ID = "custom"

  /** What each kind needs, shown when a folder isn't recognised. */
  const val SUPPORTED =
    "Piper or VITS voice: one .onnx file and tokens.txt (plus espeak-ng-data if it has one). " +
      "Kokoro voice: an .onnx file, voices.bin and tokens.txt. " +
      "Transducer listening: encoder, decoder and joiner .onnx files and tokens.txt. " +
      "Whisper listening: encoder and decoder .onnx files and tokens.txt. " +
      "SenseVoice listening: a folder named with \"sense\", one .onnx file and tokens.txt."

  @Volatile
  var found: List<CustomSpeechModel> = emptyList()
    private set

  fun folder(speechRoot: File) = File(speechRoot, FOLDER)

  fun refresh(speechRoot: File): List<CustomSpeechModel> {
    found = folder(speechRoot).listFiles().orEmpty()
      .filter { it.isDirectory }
      .sortedBy { it.name.lowercase() }
      .mapNotNull { dir -> detect(dir)?.let { CustomSpeechModel(dir, it) } }
    return found
  }

  /** Written into a model folder when it's added for one job, since a wake-word and a listening model share file names. */
  const val SLOT_FILE = "rodeai-slot.txt"

  fun markSlot(dir: File, slot: SpeechSlot) = File(dir, SLOT_FILE).writeText(slot.name)

  fun detect(dir: File): CustomSpeechKind? {
    val files = dir.listFiles().orEmpty().filter { it.isFile }.map { it.name.lowercase() }
    val slot = File(dir, SLOT_FILE).takeIf { it.isFile }?.readText()?.trim()?.let { name -> SpeechSlot.entries.firstOrNull { it.name == name } }
    val onnxFiles = files.filter { it.endsWith(".onnx") }
    if (slot == SpeechSlot.DETECTOR) return if (onnxFiles.isNotEmpty()) CustomSpeechKind.DETECTOR else null
    if (slot == SpeechSlot.WAKE_WORD) {
      return if ("tokens.txt" in files && listOf("encoder", "decoder", "joiner").all { part -> onnxFiles.any { part in it } }) CustomSpeechKind.WAKE_WORD else null
    }
    if ("tokens.txt" !in files) return null
    val onnx = files.filter { it.endsWith(".onnx") }
    fun has(part: String) = onnx.any { part in it }
    return when {
      "voices.bin" in files && onnx.isNotEmpty() -> CustomSpeechKind.KOKORO
      has("encoder") && has("decoder") && has("joiner") -> CustomSpeechKind.TRANSDUCER
      has("encoder") && has("decoder") -> CustomSpeechKind.WHISPER
      onnx.isNotEmpty() && "sense" in dir.name.lowercase() -> CustomSpeechKind.SENSE_VOICE
      onnx.isNotEmpty() -> CustomSpeechKind.VITS
      else -> null
    }
  }

  fun voiceOptions(): List<VoiceOption> = found.filter { it.kind.slot == SpeechSlot.VOICE }.map(::CustomVoice)

  fun listenOptions(): List<ListenOption> = found.filter { it.kind.slot == SpeechSlot.LISTEN }.map(::CustomListen)

  fun inSlot(slot: SpeechSlot): List<CustomSpeechModel> = found.filter { it.kind.slot == slot }

  /** The .onnx file whose name has [part], preferring the smaller int8 copy when both are there. */
  internal fun onnx(dir: File, part: String = ""): File {
    val matches = dir.listFiles().orEmpty().filter { it.isFile && it.name.endsWith(".onnx") && part in it.name.lowercase() }
    return matches.sortedByDescending { "int8" in it.name }.firstOrNull()
      ?: throw IllegalStateException("${dir.name} has no .onnx file with \"$part\" in its name")
  }
}

private class CustomVoice(private val model: CustomSpeechModel) : VoiceOption {
  override val id = model.id
  override val name = model.name
  override val description = "Your own ${model.kind.label}."
  override val canMakeRealSounds = false
  override val partId = CustomSpeechModels.PART_ID

  override fun activate(speechRoot: File): VoiceEngine {
    val dir = model.folder
    val tokens = File(dir, "tokens.txt").path
    val dataDir = File(dir, "espeak-ng-data").takeIf { it.isDirectory }?.path.orEmpty()
    val config = when (model.kind) {
      CustomSpeechKind.KOKORO -> OfflineTtsModelConfig(
        kokoro = OfflineTtsKokoroModelConfig(
          model = CustomSpeechModels.onnx(dir).path,
          voices = File(dir, "voices.bin").path,
          tokens = tokens,
          dataDir = dataDir,
        ),
        numThreads = CUSTOM_VOICE_THREADS,
      )
      else -> OfflineTtsModelConfig(
        vits = OfflineTtsVitsModelConfig(model = CustomSpeechModels.onnx(dir).path, tokens = tokens, dataDir = dataDir),
        numThreads = CUSTOM_VOICE_THREADS,
      )
    }
    return SherpaVoiceEngine(OfflineTts(config = OfflineTtsConfig(model = config)))
  }
}

private const val CUSTOM_VOICE_THREADS = 2

private class SherpaVoiceEngine(private val tts: OfflineTts) : VoiceEngine {
  override val sampleRate = tts.sampleRate()

  private fun config() = GenerationConfig(sid = 0, speed = 1.0f)

  override fun warmUp() {
    tts.generateWithConfig("Okay.", config())
  }

  override fun make(text: String, onChunk: (FloatArray) -> Boolean) {
    tts.generateWithConfigAndCallback(text, config(), AudioChunkCallback { samples -> if (onChunk(samples)) 1 else 0 })
  }

  override fun release() = tts.release()
}

private class CustomListen(private val model: CustomSpeechModel) : ListenOption {
  override val id = model.id
  override val name = model.name
  override val description = "Your own ${model.kind.label}."
  override val partId = CustomSpeechModels.PART_ID

  override fun activate(speechRoot: File): Listener {
    val dir = model.folder
    val tokens = File(dir, "tokens.txt").path
    val modelConfig = when (model.kind) {
      CustomSpeechKind.TRANSDUCER -> OfflineModelConfig(
        transducer = OfflineTransducerModelConfig(
          encoder = CustomSpeechModels.onnx(dir, "encoder").path,
          decoder = CustomSpeechModels.onnx(dir, "decoder").path,
          joiner = CustomSpeechModels.onnx(dir, "joiner").path,
        ),
        tokens = tokens,
        numThreads = LISTEN_THREADS,
      )
      CustomSpeechKind.WHISPER -> OfflineModelConfig(
        whisper = OfflineWhisperModelConfig(
          encoder = CustomSpeechModels.onnx(dir, "encoder").path,
          decoder = CustomSpeechModels.onnx(dir, "decoder").path,
        ),
        tokens = tokens,
        numThreads = LISTEN_THREADS,
      )
      else -> OfflineModelConfig(
        senseVoice = OfflineSenseVoiceModelConfig(model = CustomSpeechModels.onnx(dir).path, useInverseTextNormalization = true),
        tokens = tokens,
        numThreads = LISTEN_THREADS,
      )
    }
    return RecognizerListener(OfflineRecognizerConfig(featConfig = FeatureConfig(sampleRate = LISTEN_SAMPLE_RATE, featureDim = 80), modelConfig = modelConfig))
  }
}
