package io.github.rdilipkumar.companion.voice.options

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineSenseVoiceModelConfig
import io.github.rdilipkumar.companion.models.SpeechCatalog
import java.io.File

/** Listen option: SenseVoice. To remove it, delete this file and its line in [ListenOptions.all]. */
object SenseVoiceListen : ListenOption {
  override val id = "sensevoice"
  override val name = "SenseVoice"
  override val description = "The fastest in my speed tests (about 230 MB). Set to English here. Not tried on your voice yet."
  override val partId = SpeechCatalog.SENSE_VOICE.id

  override fun activate(speechRoot: File): Listener {
    val dir = File(speechRoot, SpeechCatalog.SENSE_VOICE.installedAs)
    return RecognizerListener(
      OfflineRecognizerConfig(
        featConfig = FeatureConfig(sampleRate = LISTEN_SAMPLE_RATE, featureDim = 80),
        modelConfig = OfflineModelConfig(
          senseVoice = OfflineSenseVoiceModelConfig(
            model = File(dir, "model.int8.onnx").path,
            language = "en",
            useInverseTextNormalization = true,
          ),
          tokens = File(dir, "tokens.txt").path,
          numThreads = LISTEN_THREADS,
        ),
      ),
    )
  }
}
