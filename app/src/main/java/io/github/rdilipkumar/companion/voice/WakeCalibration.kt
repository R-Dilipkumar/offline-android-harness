package io.github.rdilipkumar.companion.voice

import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.KeywordSpotterConfig
import com.k2fsa.sherpa.onnx.OnlineModelConfig
import com.k2fsa.sherpa.onnx.OnlineTransducerModelConfig
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Tunes the wake phrase on recordings of the user saying it. The wake model matches word pieces, not a voice, so
 * this tries spellings of the phrase (the typed one, and how the listening model heard each recording), starting at
 * the default sensitivity and only going more sensitive when the user's recordings need it.
 */
class WakeCalibration(private val files: WakeModelFiles, private val workDir: File) {
  data class Spelling(val pieces: List<String>, val threshold: Float, val caught: Set<Int>)

  data class Result(val spellings: List<Spelling>, val clips: Int) {
    val caught: Int get() = spellings.flatMap { it.caught }.toSet().size

    /** The keywords file: one line per spelling, each with its own threshold, all under one label. */
    fun keywords(label: String): String =
      spellings.joinToString("") { "${it.pieces.joinToString(" ")} #${"%.2f".format(java.util.Locale.ROOT, it.threshold)} @$label\n" }
  }

  fun run(clips: List<FloatArray>, candidates: List<List<String>>): Result {
    val spellings = candidates.distinct().mapNotNull { pieces ->
      var best: Spelling? = null
      for (threshold in THRESHOLDS) {
        val caught = clips.indices.filter { detects(pieces, threshold, clips[it]) }.toSet()
        if (best == null || caught.size > best.caught.size) best = Spelling(pieces, threshold, caught)
        if (caught.size == clips.size) break
      }
      best?.takeIf { it.caught.isNotEmpty() }
    }
    return Result(spellings.sortedByDescending { it.caught.size }.take(MAX_SPELLINGS), clips.size)
  }

  /** How many of [clips] the finished [keywords] catch; for checking a result on clips it wasn't tuned on. */
  fun count(keywords: String, clips: List<FloatArray>): Int {
    val spotter = spotter(keywords)
    try {
      return clips.count { heard(spotter, it) }
    } finally {
      spotter.release()
    }
  }

  private fun detects(pieces: List<String>, threshold: Float, clip: FloatArray): Boolean {
    val spotter = spotter("${pieces.joinToString(" ")} #$threshold @TRY\n")
    try {
      return heard(spotter, clip)
    } finally {
      spotter.release()
    }
  }

  private fun heard(spotter: KeywordSpotter, clip: FloatArray): Boolean {
    val stream = spotter.createStream()
    try {
      stream.acceptWaveform(clip, SAMPLE_RATE)
      stream.acceptWaveform(FloatArray(SAMPLE_RATE * TAIL_MS / 1000), SAMPLE_RATE)
      while (spotter.isReady(stream)) {
        spotter.decode(stream)
        if (spotter.getResult(stream).keyword.isNotEmpty()) return true
      }
      return false
    } finally {
      stream.release()
    }
  }

  private fun spotter(keywords: String): KeywordSpotter {
    val file = File(workDir, "wake-calibration-keywords.txt").apply { writeText(keywords) }
    return KeywordSpotter(
      config = KeywordSpotterConfig(
        featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
        modelConfig = OnlineModelConfig(
          transducer = OnlineTransducerModelConfig(encoder = files.encoder.path, decoder = files.decoder.path, joiner = files.joiner.path),
          tokens = files.tokens.path,
          numThreads = 1,
          modelType = files.modelType,
        ),
        keywordsFile = file.path,
        keywordsScore = WakeWordDetector.SCORE,
        keywordsThreshold = WakeWordDetector.THRESHOLD,
      ),
    )
  }

  companion object {
    const val SAMPLE_RATE = 16_000
    private const val TAIL_MS = 600
    private const val MAX_SPELLINGS = 4
    /**
     * The default (0.15, best on the bench: 32 of 36 clips, no false alarms in 44 min) first, then more sensitive.
     * Never stricter: tuned stricter on 3 clips of one voice it caught 5 of 9 other clips, against 8 at the default.
     */
    val THRESHOLDS = listOf(0.15f, 0.12f, 0.10f, 0.08f, 0.05f)

    /** A 16-bit mono PCM WAV, resampled to 16 kHz if it's recorded at another rate (the bench clips are 24 kHz). */
    fun readWav(file: File): FloatArray {
      val bytes = file.readBytes()
      if (bytes.size < 44 || String(bytes, 0, 4) != "RIFF") throw IOException("${file.name} isn't a WAV file")
      var rate = SAMPLE_RATE
      var offset = 12
      while (offset + 8 <= bytes.size) {
        val id = String(bytes, offset, 4)
        val size = ByteBuffer.wrap(bytes, offset + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        if (id == "fmt ") {
          // slice(): absolute reads on a wrapped buffer count from the array's start, not from offset.
          val fmt = ByteBuffer.wrap(bytes, offset + 8, size).slice().order(ByteOrder.LITTLE_ENDIAN)
          if (fmt.getShort(2).toInt() != 1 || fmt.getShort(14).toInt() != 16) throw IOException("${file.name} isn't mono 16-bit sound")
          rate = fmt.getInt(4)
        }
        if (id == "data") {
          val data = ByteBuffer.wrap(bytes, offset + 8, minOf(size, bytes.size - offset - 8)).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
          return resample(FloatArray(data.remaining()) { data.get(it) / 32768f }, rate)
        }
        offset += 8 + size
      }
      throw IOException("${file.name} has no sound data")
    }

    private fun resample(samples: FloatArray, rate: Int): FloatArray {
      if (rate == SAMPLE_RATE) return samples
      val out = FloatArray((samples.size.toLong() * SAMPLE_RATE / rate).toInt())
      for (i in out.indices) {
        val at = i.toDouble() * rate / SAMPLE_RATE
        val j = at.toInt().coerceAtMost(samples.size - 1)
        val next = (j + 1).coerceAtMost(samples.size - 1)
        out[i] = (samples[j] + (samples[next] - samples[j]) * (at - j)).toFloat()
      }
      return out
    }
  }
}
