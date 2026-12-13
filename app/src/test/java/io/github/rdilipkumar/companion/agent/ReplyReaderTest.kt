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
  fun aToolWrittenAsPlainTextIsHeldBackAndNamed() {
    val reader = ReplyReader(listOf("log_read", "remember"))
    assertEquals("", feed(reader, "log", "_read", "{days_ago:1}"))
    assertEquals("log_read", reader.plainCallName())
    assertFalse(reader.callStarted)
  }

  @Test
  fun aWordThatStartsLikeAToolIsShownOnceItIsNotOne() {
    val reader = ReplyReader(listOf("remember"))
    assertEquals("", reader.add("remember"))
    assertEquals("remember to drink water", reader.add(" to drink water"))
    assertEquals(null, reader.plainCallName())
    assertEquals("", reader.flush())
  }

  @Test
  fun heldBackTextIsShownByFlush() {
    val reader = ReplyReader(listOf("remember"))
    assertEquals("", reader.add("remem"))
    assertEquals("remem", reader.flush())
  }

  @Test
  fun strayControlMarkersAreNotShown() {
    val reader = ReplyReader()
    assertEquals("Done.", feed(reader, "Done.<turn|>"))
  }

  @Test
  fun toolNamesTypedAsPlainTextInOtherShapesAreCaught() {
    fun plain(text: String) = ReplyReader(listOf("device", "phone_button")).apply { add(text) }.plainCallName()
    assertEquals("device", plain("device:flashlight:on"))
    assertEquals("device", plain("device action=media value=pause"))
    assertEquals("phone_button", plain("phone_button: notifications"))
    assertEquals(null, plain("devices are fine"))
    assertEquals(null, plain("The device is on."))
  }

  @Test
  fun aToolWrittenAsPlainTextAfterAMoodTagIsStillHeldBackAndNamed() {
    val reader = ReplyReader(listOf("find_app"))
    val shown = feed(reader, "[happy] ", "find_app", "{job:<|\"|>notes<|\"|>}")
    assertEquals("[happy] ", shown)
    assertEquals("find_app", reader.plainCallName())
  }

  @Test
  fun voiceHintsFollowTheVoiceSettings() {
    assertEquals("", AgentPrompts.voiceHints(realSounds = false))
    assertTrue("<sigh>" in AgentPrompts.voiceHints(realSounds = true))
  }
}
