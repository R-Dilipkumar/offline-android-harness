package io.github.rdilipkumar.companion.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class WakePhraseTest {
  @Test
  fun removesTheWakeWord() {
    assertEquals("Add milk to my list.", WakePhrase.remove("Hey Companion, add milk to my list."))
    assertEquals("Add milk.", WakePhrase.remove("hey companion add milk."))
  }

  @Test
  fun justTheWakeWordLeavesNothing() {
    assertEquals("", WakePhrase.remove("Hey, Companion."))
    assertEquals("", WakePhrase.remove("Companion"))
  }

  @Test
  fun dropsWhatWasSaidBeforeIt() {
    assertEquals("What time is it?", WakePhrase.remove("so anyway. Hey Companion, what time is it?"))
  }

  @Test
  fun aMisheardNameIsStillTheWakePhrase() {
    assertEquals("Add milk.", WakePhrase.remove("Hey Compton, add milk."))
    assertEquals("", WakePhrase.remove("Hey Johns.", "Hey Jarvis"))
    assertEquals("", WakePhrase.remove("Hey, Johnny.", "Hey Jarvis"))
    assertEquals("What's the time?", WakePhrase.remove("Hey Jarvis, what's the time?", "Hey Jarvis"))
  }

  @Test
  fun withoutTheGreetingOrNameTheTextStays() {
    assertEquals("Add milk to my list.", WakePhrase.remove("add milk to my list.", "Hey Jarvis"))
  }
}
