package io.github.rdilipkumar.companion.voice

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import java.io.File

const val MIC_SAMPLE_RATE = 16_000

/** Silero VAD listens in windows of exactly this many samples: 32 ms. */
const val MIC_FRAME_SAMPLES = 512

/** Listens for the wake word. Call from one thread. */
class WakeWordDetector(files: WakeModelFiles, keywordsLine: String, keywordsFile: File) {
  private val spotter = KeywordSpotter(
    config = KeywordSpotterConfig(
      featConfig = FeatureConfig(sampleRate = MIC_SAMPLE_RATE, featureDim = 80),
      modelConfig = OnlineModelConfig(
        transducer = OnlineTransducerModelConfig(
          encoder = files.encoder.path,
          decoder = files.decoder.path,
          joiner = files.joiner.path,
        ),
        tokens = files.tokens.path,
        numThreads = 1,
        modelType = files.modelType,
      ),
      keywordsFile = keywordsFile.apply { writeText(keywordsLine) }.path,
      keywordsScore = SCORE,
      keywordsThreshold = THRESHOLD,
    ),
  )
  private val stream = spotter.createStream()

  /** Returns true when the wake word has just been heard. */
  fun accept(frame: FloatArray): Boolean {
    stream.acceptWaveform(frame, MIC_SAMPLE_RATE)
    var heard = false
    while (spotter.isReady(stream)) {
      spotter.decode(stream)
      if (spotter.getResult(stream).keyword.isNotEmpty()) {
        spotter.reset(stream)
        heard = true
      }
    }
    return heard
  }

  fun release() {
    stream.release()
    spotter.release()
  }

  companion object {
    // The most sensitive settings tested: 32 of 36 clips caught, no false alarms in 44 min of speech.
    const val SCORE = 2.0f
    const val THRESHOLD = 0.15f
  }
}

/** A wake-word model's files: the built-in one, or one the user added. */
data class WakeModelFiles(val encoder: File, val decoder: File, val joiner: File, val tokens: File, val modelType: String) {
  companion object {
    fun builtIn(dir: File) = WakeModelFiles(
      File(dir, "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
      File(dir, "decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
      File(dir, "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx"),
      File(dir, "tokens.txt"),
      "zipformer2",
    )
  }
}

/** Finds where speech starts and stops. Call from one thread. */
class VoiceDetector(modelFile: File) {
  private val vad = Vad(
    config = VadModelConfig(
      sileroVadModelConfig = SileroVadModelConfig(
        model = modelFile.path,
        threshold = 0.5f,
        minSilenceDuration = END_OF_SPEECH_SILENCE_SEC,
        minSpeechDuration = 0.25f,
        windowSize = MIC_FRAME_SAMPLES,
        maxSpeechDuration = 25f,
      ),
      sampleRate = MIC_SAMPLE_RATE,
      numThreads = 1,
    ),
  )

  fun accept(frame: FloatArray) = vad.acceptWaveform(frame)

  val isHearingSpeech: Boolean get() = vad.isSpeechDetected()

  /** Returns a finished stretch of speech, if there is one. */
  fun takeSpeech(): FloatArray? {
    if (vad.empty()) return null
    val samples = vad.front().samples
    vad.pop()
    return samples
  }

  fun reset() {
    vad.clear()
    vad.reset()
  }

  fun release() = vad.release()

  companion object {
    const val END_OF_SPEECH_SILENCE_SEC = 0.6f
  }
}
