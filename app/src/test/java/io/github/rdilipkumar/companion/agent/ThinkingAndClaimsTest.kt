package io.github.rdilipkumar.companion.agent

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThinkingAndClaimsTest {
  @Test
  fun thinkingIsNotShown() {
    val reader = ReplyReader()
    reader.add("<|channel>thought\nThe user wants the note.")
    assertEquals("", reader.visibleText())
    reader.add("<channel|>Your roadmap has six months.")
    assertEquals("Your roadmap has six months.", reader.visibleText())
  }

  @Test
  fun unfinishedThinkingStaysHidden() {
    val reader = ReplyReader()
    assertEquals("", reader.add("<|channel>thought I should use note_read"))
    assertEquals("", reader.flush())
  }

  @Test
  fun claimsOfDoneWorkAreCaught() {
    assertTrue(Promises.claimsDone("I have saved that your favorite color is teal."))
    assertTrue(Promises.claimsDone("Done. I've added milk to Groceries."))
    assertTrue(Promises.claimsDone("I saved it."))
    assertTrue(Promises.claimsDone("The action to add a note to Google Keep was created."))
    assertTrue(Promises.isPromise("I found that Keep accepts shared text and searches. I can now make an action to save text to Keep."))
    assertFalse(Promises.claimsDone("Your favourite colour is teal."))
    assertFalse(Promises.claimsDone("I think it's teal."))
  }
}
