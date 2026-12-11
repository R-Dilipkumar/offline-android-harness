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

  private val settingsLines = listOf(
    "global animator_duration_scale=1.0",
    "global window_animation_scale=1.0",
    "system peak_refresh_rate=120",
    "secure user_refresh_rate=120",
    "system font_scale=1.15",
    "system cursor_size=1",
    "global screen_size_x=1220",
    "global adb_enabled=1",
  )

  @Test
  fun findsSettingsByWordsInTheirNames() {
    val animator = PhoneTools.findSettings(PhoneTools.settingWordsFrom("animator duration scale"), settingsLines, 8)
    assertEquals("global animator_duration_scale=1.0", animator.first())
    assertEquals(
      listOf("system peak_refresh_rate=120", "secure user_refresh_rate=120"),
      PhoneTools.findSettings(PhoneTools.settingWordsFrom("refresh rate"), settingsLines, 8),
    )
  }

  @Test
  fun rarerWordsRankFirstWhenNoNameHasThemAll() {
    val font = PhoneTools.findSettings(PhoneTools.settingWordsFrom("the font size setting"), settingsLines + "system font_weight=0", 8)
    assertEquals("system font_scale=1.15", font.first())
  }

  @Test
  fun unknownWordsFindNothing() {
    assertEquals(emptyList<String>(), PhoneTools.findSettings(PhoneTools.settingWordsFrom("teleporter"), settingsLines, 8))
    assertEquals(emptyList<String>(), PhoneTools.settingWordsFrom("the settings"))
  }
}
