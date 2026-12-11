package io.github.rdilipkumar.companion.voice

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assume.assumeTrue
import org.junit.Test

class WakeTokensTest {
  private val small = setOf("▁HE", "Y", "▁COMP", "AN", "ION", "▁RO", "DE", "A", "I")

  @Test
  fun spellsAPhraseInTheModelsPieces() {
    assertEquals("▁HE Y ▁COMP AN ION @HEY_COMPANION\n", WakeTokens.keywordsLine("Hey Companion", small))
    assertEquals(listOf("▁HE", "Y", "▁RO", "DE", "A", "I"), WakeTokens.split("hey, Rodeai!", small))
    assertNull(WakeTokens.split("hey zebra", small))
  }

  /** The real built-in model's tokens give the same pieces as its own splitter (bpe.model), checked on the PC. */
  @Test
  fun matchesTheBuiltInModelsSplitter() {
    val tokens = File("../models/speech/sherpa-onnx-kws-zipformer-gigaspeech-3.3M-2024-01-01/tokens.txt")
    assumeTrue("The wake model isn't on this PC", tokens.isFile)
    val all = WakeTokens.read(tokens)
    assertEquals(listOf("▁HE", "LL", "O", "▁JA", "R", "VI", "S"), WakeTokens.split("Hello Jarvis", all))
    assertEquals(listOf("▁HE", "Y", "▁DI", "LI", "P"), WakeTokens.split("Hey Dilip", all))
  }
}
