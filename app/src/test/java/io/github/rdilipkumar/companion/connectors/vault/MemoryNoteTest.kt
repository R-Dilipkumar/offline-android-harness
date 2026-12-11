package io.github.rdilipkumar.companion.connectors.vault

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryNoteTest {
  @Test
  fun addsUnderTheSection() {
    val (note, replaced) = MemoryNote.withFact(MemoryNote.empty(), "Preferences", "Favourite colour is teal.", "2026-12-11")
    assertNull(replaced)
    assertEquals(listOf(MemoryNote.Line("Preferences", "Favourite colour is teal (2026-12-11)")), MemoryNote.lines(note))
  }

  @Test
  fun replacesALineAboutTheSameSubject() {
    val first = MemoryNote.withFact(MemoryNote.empty(), "Preferences", "The user's favorite color is teal", "2026-12-10").first
    val (note, replaced) = MemoryNote.withFact(first, "Preferences", "My favourite colour is blue", "2026-12-11")
    assertEquals("The user's favorite color is teal (2026-12-10)", replaced)
    assertEquals(listOf("My favourite colour is blue (2026-12-11)"), MemoryNote.lines(note).map { it.text })
  }

  @Test
  fun subjects() {
    assertEquals("favourite colour", MemoryNote.subject("The user's favorite color is teal."))
    assertEquals("sister's birthday", MemoryNote.subject("My sister's birthday is 4 March (2026-12-11)"))
    assertEquals("", MemoryNote.subject("Likes long walks"))
  }

  @Test
  fun forgets() {
    val note = MemoryNote.withFact(MemoryNote.empty(), "Preferences", "Favourite colour is teal", "2026-12-11").first
    val (after, removed) = MemoryNote.without(note, "favorite color")
    assertEquals(1, removed.size)
    assertTrue(MemoryNote.lines(after).isEmpty())
  }

  @Test
  fun unknownSectionsGoToOther() {
    assertEquals("People", MemoryNote.section("people"))
    assertEquals("About you", MemoryNote.section("you"))
    assertEquals("Other", MemoryNote.section("weather"))
    assertEquals("Other", MemoryNote.section(null))
  }

  @Test
  fun promptShowsOnlyFilledSections() {
    val note = MemoryNote.withFact(MemoryNote.empty(), "People", "Asha is my sister", "2026-12-11").first
    assertEquals("What you remember about the user (from their memory note):\nPeople:\n- Asha is my sister (2026-12-11)", MemoryNote.forPrompt(note, 1500))
    assertNull(MemoryNote.forPrompt(MemoryNote.empty(), 1500))
  }

  @Test
  fun movesOldFactsIntoOther() {
    val note = MemoryNote.migrated("# What I know about you\n\n- Likes tea (2026-12-01)\n")
    assertEquals(listOf(MemoryNote.Line("Other", "Likes tea (2026-12-01)")), MemoryNote.lines(note))
  }
}
