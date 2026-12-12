package io.github.rdilipkumar.companion.connectors.vault

import io.github.rdilipkumar.companion.agent.tools.OutsideText
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object VaultTools {
  const val GUIDE =
    "You forget everything said in a chat once it ends, except the memory note at the end of these instructions. " +
      "Use memory to save or forget a fact about the user, and search_notes to look up what they told you or wrote before."

  val memoryActions = listOf("save", "forget")

  val memory = ToolSpec(
    name = "memory",
    description = "Saves a fact about the user in their memory note so you know it in every later chat (a newer fact " +
      "about the same thing replaces the old one), or forgets one. Use it whenever the user says remember or forget.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "save or forget.", choices = memoryActions),
      ToolParam("fact", ParamType.TEXT, "One short sentence, like: Favourite colour is teal. To forget: what it's about."),
      ToolParam("section", ParamType.TEXT, "Where it belongs, when saving.", required = false, choices = MemoryNote.SECTIONS),
    ),
    risk = Risk.CHANGE,
    sendsOut = ToolSpec.whenActionIs("save"),
  )

  val searchNotes = ToolSpec(
    name = "search_notes",
    description = "Searches the user's notes for words. Use it when they ask about something they told you or wrote down.",
    params = listOf(ToolParam("query", ParamType.TEXT, "The words or topic to look for.")),
    risk = Risk.READ,
    bringsOutsideText = OutsideText.KEPT,
  )

  val all = listOf(memory, searchNotes)
}
