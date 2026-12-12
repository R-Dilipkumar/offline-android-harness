package io.github.rdilipkumar.companion.connectors.phone

import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PhoneToolsTest {
  @Test
  fun volumeTakesPercentsAndSteps() {
    assertEquals(LevelValue.Percent(30), PhoneTools.level("30%"))
    assertEquals(LevelValue.Step(up = false), PhoneTools.level("down"))
    assertEquals(LevelValue.Percent(0), PhoneTools.level("mute"))
    assertThrows(ToolInputException::class.java) { PhoneTools.level("150") }
    assertThrows(ToolInputException::class.java) { PhoneTools.level("loud") }
  }

  @Test
  fun flashlightAndMediaWordsAreUnderstood() {
    assertEquals(true, PhoneTools.onOff("ON"))
    assertEquals(false, PhoneTools.onOff("off"))
    assertEquals("next", PhoneTools.mediaAction("skip"))
    assertEquals("pause", PhoneTools.mediaAction("stop"))
    assertThrows(ToolInputException::class.java) { PhoneTools.mediaAction("rewind") }
  }
}
