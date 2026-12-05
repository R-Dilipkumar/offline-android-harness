package io.github.rdilipkumar.companion.voice.options

import org.junit.Assert.assertEquals
import org.junit.Test

class RealSoundsFeelingTest {
  @Test
  fun keepsTheSoundsThatWorkWhenOn() {
    assertEquals("<sigh> Oh no.", RealSoundsFeeling.prepare("<sigh> Oh no.", soundsOn = true))
    assertEquals("<LAUGH> Ha.", RealSoundsFeeling.prepare("<LAUGH> Ha.", soundsOn = true))
  }

  @Test
  fun dropsMadeUpTagsSoTheyAreNotReadOut() {
    assertEquals("Are you sure?", RealSoundsFeeling.prepare("<pause> Are you sure?", soundsOn = true))
  }

  @Test
  fun dropsEverySoundWhenOff() {
    assertEquals("Oh no.", RealSoundsFeeling.prepare("<sigh> Oh no.", soundsOn = false))
  }

  @Test
  fun aSoundAloneIsNothingWhenOff() {
    assertEquals("", RealSoundsFeeling.prepare("<breath>", soundsOn = false))
  }
}
