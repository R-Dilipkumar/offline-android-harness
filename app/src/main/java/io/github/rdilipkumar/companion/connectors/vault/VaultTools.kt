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

  val listActions = listOf("add", "read", "tick")

  val list = ToolSpec(
    name = "list",
    description = "Adds to, reads, or ticks off things on one of the user's lists, like groceries or to-do.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "add, read what's left, or tick off one thing.", choices = listActions),
      ToolParam("list", ParamType.TEXT, "The list's name, like Groceries."),
      ToolParam("items", ParamType.TEXT_LIST, "The things to add or tick off.", required = false),
    ),
    risk = Risk.CHANGE,
    actionRisks = mapOf("read" to Risk.READ),
    onByDefault = false,
  )

  val noteActions = listOf("write", "read")

  val note = ToolSpec(
    name = "note",
    description = "Writes a note (or adds to the note with that title), or reads one of the user's notes by its title.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "write or read.", choices = noteActions),
      ToolParam("title", ParamType.TEXT, "The note's title. Needed to read; to write, only if the user gave one.", required = false),
      ToolParam("text", ParamType.TEXT, "What to write.", required = false),
    ),
    risk = Risk.CHANGE,
    actionRisks = mapOf("read" to Risk.READ),
    onByDefault = false,
    bringsOutsideText = OutsideText.KEPT,
  )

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

  val readDiary = ToolSpec(
    name = "read_diary",
    description = "Reads the diary of what the user asked and what you did on one day. Use it for questions about an earlier day or earlier today.",
    params = listOf(ToolParam("days_ago", ParamType.WHOLE_NUMBER, "0 for today, 1 for yesterday, and so on.")),
    risk = Risk.READ,
    bringsOutsideText = OutsideText.KEPT,
    onByDefault = false,
  )

  val searchNotes = ToolSpec(
    name = "search_notes",
    description = "Searches the user's notes, lists and diary for words. Use it when they ask about something they told you or wrote down.",
    params = listOf(ToolParam("query", ParamType.TEXT, "The words or topic to look for.")),
    risk = Risk.READ,
    bringsOutsideText = OutsideText.KEPT,
  )

  val all = listOf(list, note, memory, readDiary, searchNotes)
}
