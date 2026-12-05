package io.github.rdilipkumar.companion.voice.options

import android.util.Log
import com.k2fsa.sherpa.onnx.GenerationConfig
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsSupertonicModelConfig
import io.github.rdilipkumar.companion.models.SpeechCatalog
import java.io.File

private const val TAG = "Companion"
private const val THREADS = 2
private const val SILENCE_BETWEEN_PARTS_SEC = "0.08"
private const val STEPS = 5  // the default. 2 and 3 screech (peaks at full scale, up to 14% harsh noise: bench/voice_quality.py)

/** Voice options: Supertonic 3. To remove them, delete this file and their lines in [VoiceOptions.all]. */
private class SupertonicVoice(
  override val id: String,
  override val name: String,
  override val description: String,
  private val speakerId: Int,
) : VoiceOption {
  override val canMakeRealSounds = true
  override val partId = SpeechCatalog.SUPERTONIC.id

  override fun activate(speechRoot: File): VoiceEngine =
    SupertonicEngine(File(speechRoot, SpeechCatalog.SUPERTONIC.installedAs), speakerId)
}

val SupertonicVoiceOne: VoiceOption = SupertonicVoice(
  id = "supertonic-0",
  name = "Supertonic voice 1",
  description = "Clear and quick, and it can make real sighs, laughs and breaths.",
  speakerId = 0,
)

val SupertonicVoiceTwo: VoiceOption = SupertonicVoice(
  id = "supertonic-5",
  name = "Supertonic voice 2",
  description = "The same kind of voice as voice 1, but a different person. It can make the same sounds.",
  speakerId = 5,
)

private class SupertonicEngine(dir: File, private val speakerId: Int) : VoiceEngine {
  private val tts = OfflineTts(
    config = OfflineTtsConfig(
      model = OfflineTtsModelConfig(
        supertonic = OfflineTtsSupertonicModelConfig(
          durationPredictor = File(dir, "duration_predictor.int8.onnx").path,
          textEncoder = File(dir, "text_encoder.int8.onnx").path,
          vectorEstimator = File(dir, "vector_estimator.int8.onnx").path,
          vocoder = File(dir, "vocoder.int8.onnx").path,
          ttsJson = File(dir, "tts.json").path,
          unicodeIndexer = File(dir, "unicode_indexer.bin").path,
          voiceStyle = File(dir, "voice.bin").path,
        ),
        numThreads = THREADS,
      ),
    ),
  )

  override val sampleRate = tts.sampleRate()

  // It adds 0.3 s of silence between the parts of a text by default, which felt too long at every stop.
  private fun config() = GenerationConfig(
    sid = speakerId,
    speed = 1.0f,
    numSteps = STEPS,
    extra = mapOf("silence_duration" to SILENCE_BETWEEN_PARTS_SEC),
  )

  override fun warmUp() {
    val startMs = System.currentTimeMillis()
    tts.generateWithConfig("Okay.", config())
    Log.i(TAG, "Supertonic voice warmed up in ${System.currentTimeMillis() - startMs} ms")
  }

  override fun make(text: String, onChunk: (FloatArray) -> Boolean) {
    tts.generateWithConfigAndCallback(text, config(), AudioChunkCallback { samples -> if (onChunk(samples)) 1 else 0 })
  }

  override fun release() = tts.release()
}
