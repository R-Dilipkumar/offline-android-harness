package io.github.rdilipkumar.companion.voice

import io.github.rdilipkumar.companion.voice.options.CustomSpeechKind
import io.github.rdilipkumar.companion.voice.options.CustomSpeechModels
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomSpeechModelsTest {
  private fun folder(name: String, vararg files: String): File {
    val dir = File(Files.createTempDirectory("speech").toFile(), name).apply { mkdirs() }
    files.forEach { File(dir, it).writeText("x") }
    return dir
  }

  @Test
  fun tellsKindsApartByTheirFiles() {
    assertEquals(CustomSpeechKind.VITS, CustomSpeechModels.detect(folder("vits-piper-en_US-amy", "en_US-amy-low.onnx", "tokens.txt")))
    assertEquals(CustomSpeechKind.KOKORO, CustomSpeechModels.detect(folder("kokoro", "model.onnx", "voices.bin", "tokens.txt")))
    assertEquals(
      CustomSpeechKind.TRANSDUCER,
      CustomSpeechModels.detect(folder("zipformer", "encoder.int8.onnx", "decoder.onnx", "joiner.int8.onnx", "tokens.txt")),
    )
    assertEquals(CustomSpeechKind.WHISPER, CustomSpeechModels.detect(folder("whisper-tiny", "tiny-encoder.onnx", "tiny-decoder.onnx", "tokens.txt")))
    assertEquals(CustomSpeechKind.SENSE_VOICE, CustomSpeechModels.detect(folder("sense-voice-small", "model.onnx", "tokens.txt")))
  }

  @Test
  fun needsTokens() {
    assertNull(CustomSpeechModels.detect(folder("bad", "model.onnx")))
  }

  @Test
  fun prefersTheInt8File() {
    val dir = folder("z", "encoder.onnx", "encoder.int8.onnx", "tokens.txt")
    assertEquals("encoder.int8.onnx", CustomSpeechModels.onnx(dir, "encoder").name)
  }
}
