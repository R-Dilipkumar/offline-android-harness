package io.github.rdilipkumar.companion.connectors.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneSettingEntryTest {
  private val all = listOf(
    PhoneSettingEntry("global", "window_animation_scale", "1.0"),
    PhoneSettingEntry("global", "animator_duration_scale", "1.0"),
    PhoneSettingEntry("system", "screen_off_timeout", "600000"),
    PhoneSettingEntry("global", "stay_on_while_plugged_in", "0"),
  )

  @Test
  fun parsesSettingsListLines() {
    assertEquals(PhoneSettingEntry("system", "font_scale", "1.15"), PhoneSettingEntry.parse("system", "font_scale=1.15"))
    assertEquals(PhoneSettingEntry("secure", "x", "a=b"), PhoneSettingEntry.parse("secure", "x=a=b"))
    assertNull(PhoneSettingEntry.parse("system", "no equals here"))
  }

  @Test
  fun searchMatchesEveryWord() {
    assertEquals(listOf("window_animation_scale"), PhoneSettingEntry.search(all, "window animation", 10).map { it.name })
    assertEquals(2, PhoneSettingEntry.search(all, "scale", 10).size)
    assertEquals(4, PhoneSettingEntry.search(all, "", 10).size)
  }

  @Test
  fun zeroOrOneIsASwitch() {
    assertTrue(all[3].isSwitch)
  }
}
