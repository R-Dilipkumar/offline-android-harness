package io.github.rdilipkumar.companion.voice

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class WakeCalibrationTest {
  private fun wav(rate: Int, samples: ShortArray): File {
    val data = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
    data.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVE".toByteArray())
    data.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
    data.put("data".toByteArray()).putInt(samples.size * 2)
    samples.forEach { data.putShort(it) }
    return File(Files.createTempDirectory("wav").toFile(), "a.wav").apply { writeBytes(data.array()) }
  }

  @Test
  fun readsAndResamplesTo16kHz() {
    assertEquals(16_000, WakeCalibration.readWav(wav(16_000, ShortArray(16_000))).size)
    assertEquals(16_000, WakeCalibration.readWav(wav(24_000, ShortArray(24_000))).size)
    assertEquals(0.5f, WakeCalibration.readWav(wav(16_000, shortArrayOf(16_384))).single())
  }
}
