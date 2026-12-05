package io.github.rdilipkumar.companion.voice.options

import org.junit.Assert.assertEquals
import org.junit.Test

class PocketTextTest {
  @Test
  fun aClauseGetsAFullStopSoPocketKnowsWhereToStop() {
    assertEquals("Okay.", endWithFullStop("Okay,"))
    assertEquals("No full stop here.", endWithFullStop("No full stop here"))
  }

  @Test
  fun aFinishedSentenceIsLeftAlone() {
    assertEquals("Is that right?", endWithFullStop("Is that right?"))
    assertEquals("Oh no...", endWithFullStop("Oh no..."))
  }
}
