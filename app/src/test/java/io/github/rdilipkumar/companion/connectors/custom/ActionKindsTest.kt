package io.github.rdilipkumar.companion.connectors.custom

import java.io.File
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

  @Test
  fun makeActionFillsInTheValuesFromTheTemplate() {
    val made = CustomTools.fromRequest("add_to_keep", "Adds to Keep.", "intent", "intent:#Intent;S.t={text};end", emptyList())
    assertEquals(CustomAction.INTENT, made.action)
    assertEquals(listOf("text"), made.params.map { it.name })
    assertEquals(emptyList<String>(), CustomTools.problems(made, emptySet()))
  }

  @Test
  fun everyExampleConnectorIsValid() {
    val files = File("src/main/assets/connectors").listFiles().orEmpty()
    assertTrue(files.size >= 4)
    files.forEach { file ->
      val pack = CustomTools.decodePack(file.readText())
      pack.actions.forEach { assertEquals("${file.name} ${it.name}", emptyList<String>(), CustomTools.problems(it, emptySet())) }
    }
  }
}
