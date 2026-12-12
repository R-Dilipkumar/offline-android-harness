package io.github.rdilipkumar.companion.agent

/** After a job that needed a look-up and then worked, tells the model to save the way as a tool. */
object SaveHint {
  private const val DO = "do"
  private const val SAVE_TOOL = "save_tool"
  private val lookUps = setOf("find_app", "look_inside", "read_data")

  const val TEXT = "That worked. Save this way now with save_tool: the steps you used, with {blanks} for the parts that " +
    "change, like {name} or {message}. Then tell the user its name."

  /** The hint to add to [latest]'s result, or null. [earlier] are this reply's uses before it; [savedTools] the saved tools' names. */
  fun after(latest: GemmaPrompt.ToolUse, earlier: List<GemmaPrompt.ToolUse>, savedTools: Set<String>): String? {
    if (latest.call.name != DO || ToolRunner.failed(latest.result)) return null
    if (earlier.any { it.call.name == SAVE_TOOL || it.call.name in savedTools || TEXT in it.result }) return null
    return if (earlier.any { it.call.name in lookUps && !ToolRunner.failed(it.result) }) TEXT else null
  }

  /** [result] without the hint, for later requests: the hint was for that reply only. */
  fun without(result: String): String = result.replace("\n\n$TEXT", "")
}
