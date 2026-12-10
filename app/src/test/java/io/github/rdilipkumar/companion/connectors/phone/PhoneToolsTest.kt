package io.github.rdilipkumar.companion.connectors.phone

import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class PhoneToolsTest {
  @Test
  fun readsScreenTimeouts() {
    assertEquals(SettingValue.Duration(120_000), PhoneTools.value("screen_timeout", "2 minutes"))
    assertEquals(SettingValue.Duration(30_000), PhoneTools.value("screen_timeout", "30 seconds"))
    assertEquals(SettingValue.Duration(90_000), PhoneTools.value("screen_timeout", "1.5 min"))
    assertEquals(SettingValue.Duration(90_000), PhoneTools.value("screen_timeout", "90"))
  }

  @Test
  fun refusesTimeoutsOutsideWhatPhonesOffer() {
    listOf("5 seconds", "2 hours", "never").forEach {
      assertThrows(it, ToolInputException::class.java) { PhoneTools.value("screen_timeout", it) }
    }
  }

  @Test
  fun newSwitchesTakeOnAndOff() {
    assertEquals(SettingValue.Switch(true), PhoneTools.value("battery_saver", "on"))
    assertEquals(SettingValue.Switch(false), PhoneTools.value("nfc", "off"))
  }
}
