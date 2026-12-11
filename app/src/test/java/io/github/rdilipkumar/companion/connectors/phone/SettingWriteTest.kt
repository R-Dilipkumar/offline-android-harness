package io.github.rdilipkumar.companion.connectors.phone

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingWriteTest {
  @Test
  fun findsSettingWrites() {
    assertEquals(SettingWrite("global", "zen_mode", "1"), SettingWrite.of(listOf("settings", "put", "global", "zen_mode", "1")))
    assertEquals(SettingWrite("system", "font_scale", "1.1"), SettingWrite.of(listOf("settings", "--user", "0", "put", "system", "font_scale", "1.1")))
    assertEquals(SettingWrite("secure", "x", null), SettingWrite.of(listOf("settings", "delete", "secure", "x")))
    assertNull(SettingWrite.of(listOf("settings", "get", "global", "zen_mode")))
    assertNull(SettingWrite.of(listOf("cmd", "wifi", "set-wifi-enabled", "enabled")))
  }

  @Test
  fun readsAreNotLogged() {
    assertTrue(ShellReads.isRead(listOf("settings", "get", "global", "x")))
    assertTrue(ShellReads.isRead(listOf("dumpsys", "battery")))
    assertTrue(ShellReads.isRead(listOf("cmd", "wifi", "status")))
    assertFalse(ShellReads.isRead(listOf("cmd", "wifi", "set-wifi-enabled", "enabled")))
    assertFalse(ShellReads.isRead(listOf("am", "force-stop", "com.example")))
  }
}
