package io.github.rdilipkumar.companion.agent

import io.github.rdilipkumar.companion.agent.tools.GemmaToolFormat
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

/**
 * Builds prompts in Gemma 4's own chat format, the same text the template inside the GGUF produces
 * with thinking off (GemmaPromptTest checks this against a real render of that template).
 * Gemma 4 thinks only if the system turn asks for it with <|think|>, so leaving that out is all it takes.
 */
object GemmaPrompt {
  enum class Role(val tag: String) { USER("user"), MODEL("model") }

  data class ToolUse(val call: ToolCall, val result: String)

  data class Turn(val role: Role, val text: String, val toolUses: List<ToolUse> = emptyList())

  /** The part that doesn't change, so its work can be saved and reused. */
  fun prefix(system: String, tools: List<ToolSpec> = emptyList()): String =
    "<bos><|turn>system\n${clean(system)}${tools.joinToString("") { GemmaToolFormat.declaration(it) }}<turn|>\n"

  fun build(
    system: String,
    turns: List<Turn>,
    tools: List<ToolSpec> = emptyList(),
    unfinishedToolUses: List<ToolUse> = emptyList(),
  ): String = buildString {
    append(prefix(system, tools))
    for (turn in turns) {
      append("<|turn>${turn.role.tag}\n")
      turn.toolUses.forEach { append(toolUseText(it)) }
      append("${clean(turn.text)}<turn|>\n")
    }
    append("<|turn>model\n")
    unfinishedToolUses.forEach { append(toolUseText(it)) }
  }

  private fun toolUseText(use: ToolUse): String =
    GemmaToolFormat.call(use.call) + GemmaToolFormat.response(use.call.name, clean(use.result))

  // Control markers typed or pasted as text would otherwise be read as real ones and break the format.
  private val controlMarker = Regex("""<\|?(bos|eos|turn|channel|think|tool|tool_call|tool_response|image|audio|video)\|?>""")

  fun clean(text: String): String {
    var cleaned = text
    while (true) {
      val next = cleaned.replace(controlMarker, "").replace(GemmaToolFormat.QUOTE, "")
      if (next == cleaned) return cleaned.trim()
      cleaned = next
    }
  }
}
