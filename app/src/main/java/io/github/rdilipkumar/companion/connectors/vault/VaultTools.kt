package io.github.rdilipkumar.companion.connectors.vault

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object VaultTools {
  const val GUIDE =
    "You forget everything said in a chat once it ends. Use save_fact to keep a fact about the user, " +
      "memory_search or log_read to look up what the user told you or asked before, and note_read to read one of " +
      "the user's notes by its title."

  val listAdd = ToolSpec(
    name = "list_add",
    description = "Adds things to one of the user's lists, like a shopping or to-do list.",
    params = listOf(
      ToolParam("list", ParamType.TEXT, "The list's name, for example Groceries."),
      ToolParam("items", ParamType.TEXT_LIST, "The things to add, one per entry."),
    ),
    risk = Risk.CHANGE,
  )

  val listRead = ToolSpec(
    name = "list_read",
    description = "Reads what is still left to do or buy on one of the user's lists.",
    params = listOf(ToolParam("list", ParamType.TEXT, "The list's name.")),
    risk = Risk.READ,
  )

  val listCheck = ToolSpec(
    name = "list_check",
    description = "Ticks off one thing on a list once it is bought or done.",
    params = listOf(
      ToolParam("list", ParamType.TEXT, "The list's name."),
      ToolParam("item", ParamType.TEXT, "The thing to tick off."),
    ),
    risk = Risk.CHANGE,
  )

  val noteWrite = ToolSpec(
    name = "note_write",
    description = "Saves a note in the user's notes, or adds to the note with the same title.",
    params = listOf(
      ToolParam("text", ParamType.TEXT, "What to write in the note."),
      ToolParam("title", ParamType.TEXT, "A short title, only if the user gave one.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  val saveFact = ToolSpec(
    name = "save_fact",
    description = "Saves a fact about the user, like their name, what they like or an important date, so you still know it in later chats. Use it whenever the user asks you to remember something.",
    params = listOf(ToolParam("fact", ParamType.TEXT, "The fact, written as one short sentence about the user.")),
    risk = Risk.CHANGE,
  )

  val logRead = ToolSpec(
    name = "log_read",
    description = "Reads the diary of what the user asked and what you did on one day. Use it for questions about an earlier day.",
    params = listOf(ToolParam("days_ago", ParamType.WHOLE_NUMBER, "0 for today, 1 for yesterday, 2 for the day before, and so on.")),
    risk = Risk.READ,
  )

  val memorySearch = ToolSpec(
    name = "memory_search",
    description = "Searches the user's notes, lists and diary. Use it when the user asks about something they told you or wrote down before.",
    params = listOf(ToolParam("query", ParamType.TEXT, "The words or topic to look for.")),
    risk = Risk.READ,
  )

  val noteRead = ToolSpec(
    name = "note_read",
    description = "Reads one of the user's notes by its title, from anywhere in their notes folder.",
    params = listOf(ToolParam("title", ParamType.TEXT, "The note's title or name, for example Roadmap.")),
    risk = Risk.READ,
  )

  val all = listOf(listAdd, listRead, listCheck, noteWrite, noteRead, saveFact, logRead, memorySearch)
}
