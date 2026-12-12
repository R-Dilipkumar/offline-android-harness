package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class AppNameMatcherTest {
  private val chrome = InstalledApp("Chrome", "com.android.chrome")
  private val google = InstalledApp("Google", "com.google.android.googlequicksearchbox")
  private val playStore = InstalledApp("Play Store", "com.android.vending")
  private val photos = InstalledApp("Photos", "com.google.android.apps.photos")
  private val phone = InstalledApp("Phone", "com.google.android.dialer")
  private val camera = InstalledApp("Camera", "com.android.camera2")
  private val miCamera = InstalledApp("Camera", "com.android.camera")
  private val youtube = InstalledApp("YouTube", "com.google.android.youtube")
  private val youtubeMusic = InstalledApp("YouTube Music", "com.google.android.apps.youtube.music")
  private val apps = listOf(chrome, google, playStore, photos, phone, camera, youtube, youtubeMusic)

  @Test
  fun exactNameWinsWhateverTheCase() {
    assertEquals(AppMatch.Found(chrome), AppNameMatcher.match("chrome", apps))
    assertEquals(AppMatch.Found(youtube), AppNameMatcher.match("YouTube", apps))
  }

  @Test
  fun spacesAndPunctuationDoNotMatter() {
    assertEquals(AppMatch.Found(playStore), AppNameMatcher.match("playstore", apps))
    assertEquals(AppMatch.Found(youtube), AppNameMatcher.match("you tube", apps))
  }

  @Test
  fun partOfANameIsEnough() {
    assertEquals(AppMatch.Found(youtubeMusic), AppNameMatcher.match("music", apps))
    assertEquals(AppMatch.Found(chrome), AppNameMatcher.match("google chrome", apps))
  }

  @Test
  fun smallTyposAreForgiven() {
    assertEquals(AppMatch.Found(chrome), AppNameMatcher.match("crome", apps))
    assertEquals(AppMatch.Found(photos), AppNameMatcher.match("fotos", apps))
  }

  @Test
  fun twoAppsWithOneNameAreBothOffered() {
    val match = AppNameMatcher.match("camera", apps + miCamera)
    assertTrue(match is AppMatch.Several)
    assertEquals(2, (match as AppMatch.Several).apps.size)
  }

  @Test
  fun unknownNamesFindNothing() {
    assertEquals(AppMatch.None, AppNameMatcher.match("spotify", apps))
    assertEquals(AppMatch.None, AppNameMatcher.match("  ", apps))
  }

  @Test
  fun argumentsAcceptNumbersWrittenAsText() {
    val arguments = ToolArguments(mapOf("seconds" to "300", "hour" to 7.0, "label" to "  "))
    assertEquals(300L, arguments.wholeNumber("seconds"))
    assertEquals(7L, arguments.wholeNumber("hour"))
    assertEquals(null, arguments.textOrNull("label"))
    assertThrows(ToolInputException::class.java) { ToolArguments(mapOf("minute" to 7.5)).wholeNumber("minute") }
    assertThrows(ToolInputException::class.java) { ToolArguments(emptyMap()).text("name") }
  }

  @Test
  fun everySettingsPageOpensByItsName() {
    AppsTools.settingsPages.forEach { assertEquals(it, Doors.settingsPage("settings:$it")) }
    assertEquals("main", Doors.settingsPage("settings"))
    assertEquals("wifi", Doors.settingsPage("Settings: wifi"))
    assertEquals(null, Doors.settingsPage("tel:123"))
    assertThrows(ToolInputException::class.java) { Doors.settingsPage("settings:nowhere") }
  }
}
