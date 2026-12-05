package io.github.rdilipkumar.companion.agent

/**
 * Builds prompts in Gemma 4's own chat format, the same text the template inside the GGUF produces
 * with thinking off (GemmaPromptTest checks this against a real render of that template).
 * Gemma 4 thinks only if the system turn asks for it with <|think|>, so leaving that out is all it takes.
 */
object GemmaPrompt {
  enum class Role(val tag: String) { USER("user"), MODEL("model") }

  data class Turn(val role: Role, val text: String)

  /** The part that doesn't change, so its work can be saved and reused. */
  fun prefix(system: String): String = "<bos><|turn>system\n${clean(system)}<turn|>\n"

  fun build(system: String, turns: List<Turn>): String = buildString {
    append(prefix(system))
    for (turn in turns) {
      append("<|turn>${turn.role.tag}\n${clean(turn.text)}<turn|>\n")
    }
    append("<|turn>model\n")
  }

  // Control markers typed or pasted as text would otherwise be read as real ones and break the format.
  private val controlMarker = Regex("""<\|?(bos|eos|turn|channel|think|tool|tool_call|tool_response|image|audio|video)\|?>""")

  private fun clean(text: String): String = text.replace(controlMarker, "").trim()
}
