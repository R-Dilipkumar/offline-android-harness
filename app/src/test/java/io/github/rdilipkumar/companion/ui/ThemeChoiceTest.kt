package io.github.rdilipkumar.companion.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoiceTest {
  @Test
  fun oldSavedChoicesStillWork() {
    assertEquals(ThemeChoice.PHONE, ThemeChoice.byId("phone"))
    assertEquals(ThemeChoice.LIGHT, ThemeChoice.byId("light"))
    assertEquals(ThemeChoice.DARK, ThemeChoice.byId("dark"))
    assertEquals(ThemeChoice.PHONE, ThemeChoice.byId(null))
    assertEquals(ThemeChoice.PHONE, ThemeChoice.byId("gone"))
  }

  @Test
  fun followingThePhoneKeepsTheFamily() {
    assertEquals(ThemeChoice.PHONE, ThemeChoice.DARK.withFollowPhone(on = true, phoneDark = false))
    assertEquals(ThemeChoice.DAY_NIGHT, ThemeChoice.TERMINAL.withFollowPhone(on = true, phoneDark = false))
    assertEquals(ThemeChoice.DAY_NIGHT, ThemeChoice.PAPER.withFollowPhone(on = true, phoneDark = true))
  }

  @Test
  fun switchingItOffKeepsWhatIsShowing() {
    assertEquals(ThemeChoice.DARK, ThemeChoice.PHONE.withFollowPhone(on = false, phoneDark = true))
    assertEquals(ThemeChoice.LIGHT, ThemeChoice.PHONE.withFollowPhone(on = false, phoneDark = false))
    assertEquals(ThemeChoice.MIDNIGHT, ThemeChoice.DAY_NIGHT.withFollowPhone(on = false, phoneDark = true))
    assertEquals(ThemeChoice.PAPER, ThemeChoice.DAY_NIGHT.withFollowPhone(on = false, phoneDark = false))
  }

  @Test
  fun textSizeDefaultsToMedium() {
    assertEquals(TextSizeChoice.MEDIUM, TextSizeChoice.byId(null))
    assertEquals(TextSizeChoice.LARGE, TextSizeChoice.byId("large"))
  }
}
