package io.github.rdilipkumar.companion.voice.options

import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File

const val LISTEN_SAMPLE_RATE = 16_000
const val LISTEN_THREADS = 4

/** A running speech-to-text model. */
interface Listener {
  fun transcribe(samples: FloatArray): String

  fun release()
}

/**
 * One choice under Listening in Settings, with its own activate function. To remove one, delete its
 * file and its line in [ListenOptions.all]. Nothing else refers to it.
 */
interface ListenOption {
  val id: String
  val name: String
  val description: String
  val partId: String

  fun activate(speechRoot: File): Listener
}

object ListenOptions {
  private val builtIn: List<ListenOption> = listOf(ParakeetListen, MoonshineListen, SenseVoiceListen)

  val all: List<ListenOption> get() = builtIn + CustomSpeechModels.listenOptions()

  fun byId(id: String?): ListenOption = all.firstOrNull { it.id == id } ?: all.first()
}

/** What every speech-to-text option does once its model is set up. */
internal class RecognizerListener(config: OfflineRecognizerConfig) : Listener {
  private val recognizer = OfflineRecognizer(config = config)

  override fun transcribe(samples: FloatArray): String {
    val stream = recognizer.createStream()
    try {
      stream.acceptWaveform(samples, LISTEN_SAMPLE_RATE)
      recognizer.decode(stream)
      return recognizer.getResult(stream).text.trim()
    } finally {
      stream.release()
    }
  }

  override fun release() = recognizer.release()
}
