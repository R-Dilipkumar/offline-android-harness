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
class WakeWordDetector(dir: File, keywordsFile: File) {
  private val spotter = KeywordSpotter(
    config = KeywordSpotterConfig(
      featConfig = FeatureConfig(sampleRate = MIC_SAMPLE_RATE, featureDim = 80),
      modelConfig = OnlineModelConfig(
        transducer = OnlineTransducerModelConfig(
          encoder = File(dir, "encoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx").path,
          decoder = File(dir, "decoder-epoch-12-avg-2-chunk-16-left-64.int8.onnx").path,
          joiner = File(dir, "joiner-epoch-12-avg-2-chunk-16-left-64.int8.onnx").path,
        ),
        tokens = File(dir, "tokens.txt").path,
        numThreads = 1,
        modelType = "zipformer2",
      ),
      keywordsFile = keywordsFile.apply { writeText(WAKE_WORD_TOKENS) }.path,
      // The most sensitive settings tested: 32 of 36 clips caught, no false alarms in 44 min of speech.
      keywordsScore = 2.0f,
      keywordsThreshold = 0.15f,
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

  private companion object {
    // "HEY COMPANION" in the model's own tokens (made with its bpe.model on the PC: bench/run_kws_bench.sh).
    const val WAKE_WORD_TOKENS = "▁HE Y ▁COMP AN ION @HEY_COMPANION\n"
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
