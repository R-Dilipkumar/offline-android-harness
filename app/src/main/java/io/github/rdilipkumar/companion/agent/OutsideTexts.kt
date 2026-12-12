package io.github.rdilipkumar.companion.agent

import io.github.rdilipkumar.companion.agent.tools.OutsideText
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

/** Whether the model has read text that neither the user nor the app wrote, so it may be following someone else. */
object OutsideTexts {
  /** [use] ran a tool that brought in outside text. A failed run brought in only the app's own error. */
  fun brings(use: GemmaPrompt.ToolUse, specs: List<ToolSpec>): Boolean {
    if (use.result.startsWith("Error:")) return false
    val kind = specs.firstOrNull { it.name == use.call.name }?.outsideTextOf(use.call.arguments) ?: return false
    return kind != OutsideText.NONE
  }

  /** Outside text still in the chat: what earlier replies kept, not the screens cut from it. */
  fun inHistory(turns: List<GemmaPrompt.Turn>, specs: List<ToolSpec>): Boolean = turns.any { turn ->
    turn.toolUses.any { use ->
      !use.result.startsWith("Error:") && specs.firstOrNull { it.name == use.call.name }?.outsideTextOf(use.call.arguments) == OutsideText.KEPT
    }
  }
}
