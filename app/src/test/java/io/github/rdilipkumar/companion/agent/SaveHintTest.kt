package io.github.rdilipkumar.companion.agent

import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolResults
import org.junit.Assert.assertEquals
import org.junit.Test

class SaveHintTest {
  private fun use(name: String, result: String = "ok") = GemmaPrompt.ToolUse(ToolCall(name, emptyMap()), result)

  @Test
  fun aLookUpThenAWorkingDoIsSaved() {
    assertEquals(SaveHint.TEXT, SaveHint.after(use("do"), listOf(use("read_data", "+919876543210")), emptySet()))
    assertEquals(SaveHint.TEXT, SaveHint.after(use("do"), listOf(use("find_app"), use("look_inside")), emptySet()))
  }

  @Test
  fun noHintWithoutALookUpOrWhenItFailedOrWasSavedOrAlreadyHinted() {
    assertEquals(null, SaveHint.after(use("do"), emptyList(), emptySet()))
    assertEquals(null, SaveHint.after(use("do", "Error: no app"), listOf(use("read_data")), emptySet()))
    assertEquals(null, SaveHint.after(use("do"), listOf(use("read_data", "Error: Nothing found.")), emptySet()))
    assertEquals(null, SaveHint.after(use("do"), listOf(use("call_contact"), use("read_data")), setOf("call_contact")))
    assertEquals(null, SaveHint.after(use("do"), listOf(use("read_data"), use("do", "ok\n\n${SaveHint.TEXT}")), emptySet()))
    assertEquals(null, SaveHint.after(use("screen"), listOf(use("read_data")), emptySet()))
  }

  @Test
  fun laterRequestsSeeTheResultWithoutTheHint() {
    assertEquals("Sent dial tel:1 to Phone.", SaveHint.without("Sent dial tel:1 to Phone.\n\n${SaveHint.TEXT}"))
    assertEquals("Mom: +91 1", ToolResults.oneLine("\nMom: +91 1\nDad: +91 2", 120))
    assertEquals("abc…", ToolResults.oneLine("abcdef", 3))
  }
}
