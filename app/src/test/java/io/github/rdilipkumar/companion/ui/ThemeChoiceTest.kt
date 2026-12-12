package io.github.rdilipkumar.companion.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
  @Test
  fun terminalIsTheDefaultAndEarlierThemesMapToTheNearestOne() {
    assertEquals(ThemeChoice.TERMINAL, ThemeChoice.byId(null))
    assertEquals(ThemeChoice.TERMINAL, ThemeChoice.byId("gone"))
    assertEquals(ThemeChoice.DRACULA, ThemeChoice.byId("dracula"))
    assertEquals(ThemeChoice.FOLLOW_PHONE, ThemeChoice.byId("phone"))
    assertEquals(ThemeChoice.GITHUB_LIGHT, ThemeChoice.byId("light"))
    assertEquals(ThemeChoice.LATTE, ThemeChoice.byId("paper"))
    assertEquals(ThemeChoice.TOKYO_NIGHT, ThemeChoice.byId("midnight"))
  }

  @Test
  fun followingThePhoneShowsLightByDayAndTerminalAtNight() {
    assertEquals(HarnessLooks.GitHubLight, ThemeChoice.FOLLOW_PHONE.look(phoneDark = false))
    assertEquals(HarnessLooks.Terminal, ThemeChoice.FOLLOW_PHONE.look(phoneDark = true))
    assertEquals(ThemeChoice.FOLLOW_PHONE, ThemeChoice.GRUVBOX.withFollowPhone(on = true, phoneDark = false))
  }

  @Test
  fun switchingFollowOffKeepsTheLookThatIsShowing() {
    assertEquals(ThemeChoice.TERMINAL, ThemeChoice.FOLLOW_PHONE.withFollowPhone(on = false, phoneDark = true))
    assertEquals(ThemeChoice.GITHUB_LIGHT, ThemeChoice.FOLLOW_PHONE.withFollowPhone(on = false, phoneDark = false))
    assertEquals(ThemeChoice.LATTE, ThemeChoice.LATTE.withFollowPhone(on = false, phoneDark = true))
  }

  @Test
  fun everyCardIsADifferentLook() {
    assertEquals(6, ThemeChoice.cards.map { it.look(false).name }.toSet().size)
  }
}
