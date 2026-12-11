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
  fun durationsReadNaturally() {
    assertEquals("5 minutes", AppsTools.durationWords(300))
    assertEquals("1 hour 30 minutes", AppsTools.durationWords(5400))
    assertEquals("2 minutes 30 seconds", AppsTools.durationWords(150))
    assertEquals("1 second", AppsTools.durationWords(1))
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
  fun everySettingsPageIsOfferedToTheModel() {
    val target = AppsTools.open.params.single { it.name == "target" }.description
    AppsTools.settingsPages.forEach { assertTrue(it in target) }
  }
}
