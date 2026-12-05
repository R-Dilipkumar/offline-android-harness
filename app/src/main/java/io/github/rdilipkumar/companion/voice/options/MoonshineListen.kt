package io.github.rdilipkumar.companion.voice.options

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineMoonshineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import io.github.rdilipkumar.companion.models.SpeechCatalog
import java.io.File

/** Listen option: Moonshine v2 base. To remove it, delete this file and its line in [ListenOptions.all]. */
object MoonshineListen : ListenOption {
  override val id = "moonshine"
  override val name = "Moonshine"
  override val description = "Smaller than Parakeet (about 130 MB). English only. Not tried on your voice yet."
  override val partId = SpeechCatalog.MOONSHINE.id

  override fun activate(speechRoot: File): Listener {
    val dir = File(speechRoot, SpeechCatalog.MOONSHINE.installedAs)
    return RecognizerListener(
      OfflineRecognizerConfig(
        featConfig = FeatureConfig(sampleRate = LISTEN_SAMPLE_RATE, featureDim = 80),
        modelConfig = OfflineModelConfig(
          moonshine = OfflineMoonshineModelConfig(
            encoder = File(dir, "encoder_model.ort").path,
            mergedDecoder = File(dir, "decoder_model_merged.ort").path,
          ),
          tokens = File(dir, "tokens.txt").path,
          numThreads = LISTEN_THREADS,
        ),
      ),
    )
  }
}
