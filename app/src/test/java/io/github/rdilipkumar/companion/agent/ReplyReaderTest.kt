package io.github.rdilipkumar.companion.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReplyReaderTest {
  private fun feed(reader: ReplyReader, vararg pieces: String): String = pieces.joinToString("") { reader.add(it) }

  @Test
  fun plainReplyIsShownAsItComes() {
    val reader = ReplyReader()
    assertEquals("[happy] Hi there!", feed(reader, "[happy] ", "Hi ", "there!"))
    assertFalse(reader.callStarted)
    assertNull(reader.callText())
  }

  @Test
  fun toolCallIsHiddenAndRead() {
    val reader = ReplyReader()
    val shown = feed(reader, "[happy] Sure", "<|tool", "_call>", "call:open_app{name:<|\"|>Chrome<|\"|>}", "<tool_call|>")
    assertEquals("[happy] Sure", shown)
    assertTrue(reader.callFinished)
    assertEquals("call:open_app{name:<|\"|>Chrome<|\"|>}", reader.callText())
  }

  @Test
  fun unfinishedCallIsNotFinished() {
    val reader = ReplyReader()
    feed(reader, "<|tool_call>call:open_app{name:")
    assertTrue(reader.callStarted)
    assertFalse(reader.callFinished)
  }

  @Test
  fun halfMarkerIsHeldBackThenShownIfItWasText() {
    val reader = ReplyReader()
    assertEquals("Use ", reader.add("Use <"))
    assertEquals("< 3 eggs", reader.add(" 3 eggs"))
  }

  @Test
  fun strayControlMarkersAreNotShown() {
    val reader = ReplyReader()
    assertEquals("Done.", feed(reader, "Done.<turn|>"))
  }
}
