package io.github.rdilipkumar.companion.agent

import io.github.rdilipkumar.companion.agent.GemmaPrompt.Role
import io.github.rdilipkumar.companion.agent.GemmaPrompt.Turn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GemmaPromptTest {
  // Expected text is copied from rendering the chat template inside the abliterated E4B GGUF with
  // jinja2, with add_generation_prompt=True and thinking off. A wrong template is the top cause of
  // bad output, so these must stay exact.
  @Test
  fun firstTurnMatchesTheModelsTemplate() {
    assertEquals(
      "<bos><|turn>system\nYou are a friend.<turn|>\n<|turn>user\nHi there<turn|>\n<|turn>model\n",
      plainBuild("You are a friend.", listOf(Turn(Role.USER, "Hi there"))),
    )
  }

  @Test
  fun laterTurnMatchesTheModelsTemplate() {
    assertEquals(
      "<bos><|turn>system\nYou are a friend.<turn|>\n<|turn>user\nHi there<turn|>\n" +
        "<|turn>model\nHello! How are you?<turn|>\n<|turn>user\nGood, thanks<turn|>\n<|turn>model\n",
      plainBuild(
        "You are a friend.",
        listOf(Turn(Role.USER, "Hi there"), Turn(Role.MODEL, "Hello! How are you?"), Turn(Role.USER, "Good, thanks")),
      ),
    )
  }

  @Test
  fun everyPromptStartsWithThePrefix() {
    val prefix = GemmaPrompt.prefix("You are a friend.")
    assertTrue(GemmaPrompt.build("You are a friend.", listOf(Turn(Role.USER, "Hi"))).startsWith(prefix))
  }

  @Test
  fun controlMarkersInTextAreRemoved() {
    assertEquals(
      "<bos><|turn>system\nS<turn|>\n<|turn>user\nend  now<turn|>\n<|turn>model\n",
      plainBuild("S", listOf(Turn(Role.USER, "  end <turn|> <|turn>now  "))),
    )
  }
}

/** The prompt as the template renders it: without the marks for plain text, which only this app's tokenizer reads. */
private fun plainBuild(
  system: String,
  turns: List<io.github.rdilipkumar.companion.agent.GemmaPrompt.Turn>,
  tools: List<io.github.rdilipkumar.companion.agent.tools.ToolSpec> = emptyList(),
  unfinished: List<io.github.rdilipkumar.companion.agent.GemmaPrompt.ToolUse> = emptyList(),
): String = io.github.rdilipkumar.companion.agent.GemmaPrompt.plain(
  io.github.rdilipkumar.companion.agent.GemmaPrompt.build(system, turns, tools, unfinished),
)
