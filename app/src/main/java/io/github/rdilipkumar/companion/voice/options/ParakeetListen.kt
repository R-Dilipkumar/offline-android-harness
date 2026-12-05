package io.github.rdilipkumar.companion.voice.options

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineTransducerModelConfig
import io.github.rdilipkumar.companion.models.SpeechCatalog
import java.io.File

/** Listen option: Parakeet TDT v2. To remove it, delete this file and its line in [ListenOptions.all]. */
object ParakeetListen : ListenOption {
  override val id = "parakeet"
  override val name = "Parakeet"
  override val description = "The biggest of the three (about 660 MB). English only, and it understood your test speech well."
  override val partId = SpeechCatalog.PARAKEET.id

  override fun activate(speechRoot: File): Listener {
    val dir = File(speechRoot, SpeechCatalog.PARAKEET.installedAs)
    return RecognizerListener(
      OfflineRecognizerConfig(
        featConfig = FeatureConfig(sampleRate = LISTEN_SAMPLE_RATE, featureDim = 80),
        modelConfig = OfflineModelConfig(
          transducer = OfflineTransducerModelConfig(
            encoder = File(dir, "encoder.int8.onnx").path,
            decoder = File(dir, "decoder.int8.onnx").path,
            joiner = File(dir, "joiner.int8.onnx").path,
          ),
          tokens = File(dir, "tokens.txt").path,
          modelType = "nemo_transducer",
          numThreads = LISTEN_THREADS,
        ),
      ),
    )
  }
}
