package io.github.rdilipkumar.companion.connectors.custom

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActionKindsTest {
  private fun tool(action: CustomAction, template: String, vararg params: String) =
    CustomTool("test_action", "Does a test.", action, template, params.map { CustomParam(it, "The $it.") })

  @Test
  fun intentsMustBeIntentUrisWithoutAHiddenOne() {
    val keep = "intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=com.google.android.keep;end"
    assertEquals(emptyList<String>(), CustomTools.problems(tool(CustomAction.INTENT, keep, "text"), emptySet()))
    assertTrue(CustomTools.problems(tool(CustomAction.INTENT, "https://x.com/{text}", "text"), emptySet()).isNotEmpty())
    assertTrue(CustomTools.problems(tool(CustomAction.INTENT, "intent:#Intent;SEL;action=x;end", ), emptySet()).isNotEmpty())
  }

  @Test
  fun intentValuesCantChangeTheIntent() {
    val uri = CustomTools.intentUri(tool(CustomAction.INTENT, "intent:#Intent;S.t={text};end", "text"), mapOf("text" to "a;package=evil;end"))
    assertEquals("intent:#Intent;S.t=a%3Bpackage%3Devil%3Bend;end", uri)
  }

  @Test
  fun termuxValuesAreOneQuotedWord() {
    val t = tool(CustomAction.TERMUX, "du -sh /storage/emulated/0/{folder}", "folder")
    assertEquals("du -sh /storage/emulated/0/'Down load; rm -rf ~'", CustomTools.termuxCommand(t, mapOf("folder" to "Down load; rm -rf ~")))
    assertEquals("echo 'it'\\''s'", CustomTools.termuxCommand(tool(CustomAction.TERMUX, "echo {x}", "x"), mapOf("x" to "it's")))
    assertTrue(CustomTools.problems(tool(CustomAction.TERMUX, "echo '{x}'", "x"), emptySet()).isNotEmpty())
  }
}
