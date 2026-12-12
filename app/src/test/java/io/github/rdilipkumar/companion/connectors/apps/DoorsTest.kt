package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class DoorsTest {
  @Test
  fun shortActionWordsBecomeAndroidActionsAndCallOnlyDials() {
    assertEquals(Doors.VIEW, Doors.actionName("open"))
    assertEquals(Doors.VIEW, Doors.actionName(" View "))
    assertEquals(Doors.SEND, Doors.actionName("share"))
    assertEquals(Doors.DIAL, Doors.actionName("call"))
    assertEquals("android.intent.action.SET_ALARM", Doors.actionName("set alarm"))
    assertEquals("com.example.ACTION_NOTE", Doors.actionName("com.example.ACTION_NOTE"))
    assertEquals(Doors.WEB_SEARCH, Doors.actionName("web_search"))
    assertNull(Doors.actionName(" "))
    assertThrows(ToolInputException::class.java) { Doors.actionName("dial;rm") }
    assertEquals("dial", Doors.shortAction(Doors.DIAL))
  }

  @Test
  fun extrasTakeNumbersYesNoAndShortNames() {
    assertEquals(
      mapOf("android.intent.extra.alarm.LENGTH" to 300, "android.intent.extra.alarm.SKIP_UI" to true, "android.intent.extra.TEXT" to "a=b"),
      Doors.extras(listOf("android.intent.extra.alarm.LENGTH=300", "android.intent.extra.alarm.SKIP_UI=true", "text=a=b")),
    )
    assertThrows(ToolInputException::class.java) { Doors.extras(listOf("novalue")) }
  }

  @Test
  fun addressesAreToldApartFromAppNames() {
    assertTrue(Doors.isAddress("tel:+919876543210"))
    assertTrue(Doors.isAddress("https://example.com"))
    assertTrue(Doors.isAddress("content://com.android.contacts/data"))
    assertFalse(Doors.isAddress("com.android.contacts"))
    assertFalse(Doors.isAddress("Keep: notes"))
    assertTrue(Doors.isAddress("geo:0,0?q=Chennai airport"))
    assertTrue(Doors.isAddress("tel:+91 98765 43210"))
    assertFalse(Doors.isAddress("settings:wifi"))
    assertTrue(Doors.isWebLink("HTTPS://x.com"))
    assertFalse(Doors.isWebLink("tel:1"))
  }

  @Test
  fun privateAddressesAreBlocked() {
    assertNotNull(Doors.blocked("file:///sdcard/secret.txt"))
    assertNotNull(Doors.blocked("javascript:alert(1)"))
    assertTrue(Doors.blocked("intent:#Intent;action=x;end")!!.contains("fields"))
    assertNull(Doors.blocked("tel:123"))
    assertNull(Doors.blocked("WhatsApp"))
  }

  @Test
  fun commonMixUpsSayTheRightWay() {
    assertTrue(Doors.mixUp(Doors.SEND, "tel:+919811111111")!!.contains("smsto:"))
    assertTrue(Doors.mixUp(Doors.SENDTO, "tel:1")!!.contains("smsto:"))
    assertTrue(Doors.mixUp(Doors.DIAL, "smsto:1")!!.contains("tel:"))
    assertNull(Doors.mixUp(Doors.SENDTO, "smsto:+919811111111"))
    assertNull(Doors.mixUp(Doors.SEND, null))
    assertNull(Doors.mixUp(Doors.DIAL, "tel:1"))
  }

  @Test
  fun settingsWrittenAsAnActionStillOpen() {
    assertEquals("wifi", Doors.settingsPageFor("wifi", "settings"))
    assertEquals("bluetooth", Doors.settingsPageFor("Bluetooth", "open_settings"))
    assertEquals("wifi", Doors.settingsPageFor("Wi-Fi settings", "settings"))
    assertEquals("wifi", Doors.settingsPageFor("settings:wifi", null))
    assertNull(Doors.settingsPageFor("wifi", "view"))
    assertNull(Doors.settingsPageFor("tel:1", "settings"))
  }

  @Test
  fun theQuestionSaysWhatWillHappen() {
    assertEquals("dial tel:123.", Doors.describe(mapOf("action" to "dial", "target" to "tel:123")))
    assertEquals("open Keep.", Doors.describe(mapOf("target" to "Keep")))
    assertEquals("send in WhatsApp with \"hi\".", Doors.describe(mapOf("action" to "send", "app" to "WhatsApp", "text" to "hi")))
  }

  @Test
  fun anAppsDoorsAreListedUsefulFirstWithWhatTheyTake() {
    val doors = listOf(
      Door("android.intent.action.MAIN"),
      Door("android.intent.action.SEARCH"),
      Door(Doors.VIEW, schemes = setOf("https", "http"), hosts = setOf("maps.google.com", "*")),
      Door(Doors.DIAL, schemes = setOf("tel")),
      Door(Doors.DIAL),
      Door(Doors.SEND, mimeTypes = setOf("text/plain")),
      Door("com.example.SECRET_THING"),
    )
    assertEquals(
      listOf("- dial: tel:", "- view: web links on maps.google.com", "- send: text/plain", "- search", "- com.example.SECRET_THING"),
      AppDoors.summarize(doors),
    )
    assertEquals("do action=dial target=tel:123 app=com.android.contacts", AppDoors.example("com.android.contacts", doors))
    assertEquals("do action=send type=text/plain app=x.y", AppDoors.example("x.y", listOf(Door(Doors.SEND, mimeTypes = setOf("text/plain")))))
    assertNull(AppDoors.example("x.y", listOf(Door("android.intent.action.MAIN"))))
  }

  @Test
  fun manyDoorsAreCut() {
    val doors = (1..20).map { Door("com.example.ACTION_$it") }
    val lines = AppDoors.summarize(doors)
    assertEquals(AppDoors.MAX_DOORS + 1, lines.size)
    assertEquals("- and 6 more", lines.last())
  }
}
