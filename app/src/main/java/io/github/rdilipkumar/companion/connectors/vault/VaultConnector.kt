package io.github.rdilipkumar.companion.connectors.vault

import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.io.IOException
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class VaultConnector(
  private val openVault: () -> VaultFiles?,
  private val search: VaultSearch,
  private val clock: Clock = Clock.systemDefaultZone(),
) : Connector {
  override val id = "vault"
  override val title = "Notes and lists"
  override val description =
    "Keeps your lists, notes and facts, writes a diary of your chats with one file per day, and searches all of it. " +
      "They're plain text files in the app's own Memory folder, or in your Obsidian vault if you choose one in Settings. " +
      "Everything stays on this phone."
  override val onByDefault = true

  override val tools = listOf(
    Tool(VaultTools.listAdd) { listAdd(it) },
    Tool(VaultTools.listRead) { listRead(it) },
    Tool(VaultTools.listCheck) { listCheck(it) },
    Tool(VaultTools.noteWrite) { noteWrite(it) },
    Tool(VaultTools.noteRead) { noteRead(it) },
    Tool(VaultTools.saveFact) { saveFact(it) },
    Tool(VaultTools.logRead) { logRead(it) },
    Tool(VaultTools.memorySearch) { memorySearch(it) },
  )

  override suspend fun promptAddition(): String = VaultTools.GUIDE

  override suspend fun memoryNote(): String? = withContext(Dispatchers.IO) {
    val vault = openVault() ?: return@withContext null
    val facts = vault.readText(CORE_PATH)?.lines()?.filter { it.startsWith("- ") }.orEmpty()
    if (facts.isEmpty()) return@withContext null
    val kept = mutableListOf<String>()
    var length = 0
    for (fact in facts.asReversed()) {
      if (length + fact.length > MAX_FACTS_CHARS) break
      kept += fact
      length += fact.length + 1
    }
    "What you know about the user:\n" + kept.asReversed().joinToString("\n")
  }

  override suspend fun onReplyFinished(request: String, reply: String, actions: List<String>) = withContext(Dispatchers.IO) {
    val vault = openVault() ?: return@withContext
    val now = java.time.LocalDateTime.now(clock)
    val path = DailyLog.path(now.toLocalDate())
    val before = vault.readText(path) ?: DailyLog.header(now.toLocalDate())
    vault.writeText(path, before + DailyLog.entry(now.toLocalTime(), request, actions, reply))
  }

  private suspend fun listAdd(arguments: ToolArguments): String = withVault { vault ->
    val name = arguments.text("list")
    val path = listPath(vault, name)
    val title = path.substringAfterLast('/').removeSuffix(".md")
    val before = vault.readText(path) ?: MarkdownLists.newList(title)
    val (after, added) = MarkdownLists.withItemsAdded(before, arguments.textList("items"))
    if (added.isEmpty()) return@withVault "All of that was already on $title."
    vault.writeText(path, after)
    "Added ${joinWords(added)} to $title."
  }

  private suspend fun listRead(arguments: ToolArguments): String = withVault { vault ->
    val name = arguments.text("list")
    val path = listPath(vault, name)
    val title = path.substringAfterLast('/').removeSuffix(".md")
    val text = vault.readText(path) ?: return@withVault "There's no list called $title yet." + otherLists(vault)
    val open = MarkdownLists.items(text).filter { !it.done }.map { it.text }
    if (open.isEmpty()) "$title has nothing left on it." else "$title has ${open.size} left: ${open.joinToString(", ")}."
  }

  private suspend fun listCheck(arguments: ToolArguments): String = withVault { vault ->
    val name = arguments.text("list")
    val path = listPath(vault, name)
    val title = path.substringAfterLast('/').removeSuffix(".md")
    val text = vault.readText(path) ?: throw ToolFailure("There's no list called $title." + otherLists(vault))
    val (after, ticked) = MarkdownLists.withItemTicked(text, arguments.text("item"))
    vault.writeText(path, after)
    "Ticked off $ticked on $title."
  }

  private suspend fun noteWrite(arguments: ToolArguments): String = withVault { vault ->
    val text = arguments.text("text")
    val fileName = MarkdownLists.fileName(arguments.textOrNull("title") ?: titleFrom(text))
    val title = fileName.removeSuffix(".md")
    val path = "$NOTES_FOLDER/$fileName"
    val before = vault.readText(path)
    if (before == null) {
      vault.writeText(path, "# $title\n\n$text\n")
      "Saved a note called $title."
    } else {
      vault.writeText(path, before.trimEnd() + "\n\n" + text + "\n")
      "Added to the note called $title."
    }
  }

  private suspend fun noteRead(arguments: ToolArguments): String = withVault { vault ->
    val wanted = arguments.text("title")
    val paths = vault.listMarkdown().map { it.path }.filterNot { it.startsWith(DailyLog.FOLDER) }
    val names = paths.map { it.substringAfterLast('/').removeSuffix(".md") }
    val name = MarkdownLists.closestName(wanted, names)
      ?: throw ToolFailure("There's no note called $wanted. Try memory_search to look for it by its words.")
    val path = paths[names.indexOf(name)]
    val text = vault.readText(path)?.trim().orEmpty()
    if (text.isEmpty()) return@withVault "$name is empty."
    "$path:\n" + if (text.length > MAX_RESULT_CHARS) text.take(MAX_RESULT_CHARS) + "…" else text
  }

  private suspend fun saveFact(arguments: ToolArguments): String = withVault { vault ->
    val fact = arguments.text("fact").replace(Regex("\\s+"), " ").trim()
    val before = vault.readText(CORE_PATH) ?: CORE_HEADER
    if (before.lines().any { it.removePrefix("- ").substringBeforeLast(" (").equals(fact, ignoreCase = true) }) {
      return@withVault "That was already saved."
    }
    val today = LocalDate.now(clock).format(DateTimeFormatter.ISO_LOCAL_DATE)
    val separator = if (before.endsWith("\n")) "" else "\n"
    vault.writeText(CORE_PATH, "$before$separator- $fact ($today)\n")
    "Saved: $fact"
  }

  private suspend fun logRead(arguments: ToolArguments): String = withVault { vault ->
    val daysAgo = arguments.wholeNumber("days_ago")
    if (daysAgo !in 0..MAX_DAYS_BACK) throw ToolInputException("days_ago must be from 0 to $MAX_DAYS_BACK, got $daysAgo")
    val day = LocalDate.now(clock).minusDays(daysAgo)
    val text = vault.readText(DailyLog.path(day))?.removePrefix(DailyLog.header(day))?.trim()
    val dayWords = "${day.dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} ${day.format(DateTimeFormatter.ISO_LOCAL_DATE)}"
    if (text.isNullOrEmpty()) return@withVault "Nothing was written in the diary on $dayWords."
    "Diary for $dayWords:\n" + if (text.length > MAX_RESULT_CHARS) "…" + text.takeLast(MAX_RESULT_CHARS) else text
  }

  private suspend fun memorySearch(arguments: ToolArguments): String {
    val query = arguments.text("query")
    val vault = openVault() ?: throw noVault()
    val hits = try {
      search.search(vault, query, SEARCH_RESULTS)
    } catch (e: IOException) {
      throw ToolFailure("The notes could not be searched: ${e.message}", e)
    }
    if (hits.isEmpty()) return "Found nothing about \"$query\" in the notes."
    val text = hits.joinToString("\n") { hit ->
      val place = if (hit.heading.isEmpty()) hit.path else "${hit.path} (${hit.heading})"
      "- $place: ${hit.snippet.replace(Regex("\\s+"), " ").trim()}"
    }
    return "Found in the notes:\n" + text.take(MAX_RESULT_CHARS)
  }

  private suspend fun withVault(work: (VaultFiles) -> String): String = withContext(Dispatchers.IO) {
    val vault = openVault() ?: throw noVault()
    try {
      work(vault)
    } catch (e: IOException) {
      throw ToolFailure("The notes folder could not be used: ${e.message}", e)
    }
  }

  private fun titleFrom(text: String): String =
    text.split(Regex("\\s+")).take(TITLE_WORDS).joinToString(" ").filter { it.isLetterOrDigit() || it == ' ' }.ifBlank { "Note" }

  private fun noVault() = ToolFailure("No notes folder is chosen yet. The user can choose their Obsidian vault in Settings.")

  private fun listPath(vault: VaultFiles, listName: String): String {
    val paths = vault.listMarkdown(MarkdownLists.FOLDER).map { it.path }
    val names = paths.map { it.substringAfterLast('/').removeSuffix(".md") }
    MarkdownLists.closestName(listName, names)?.let { return paths[names.indexOf(it)] }
    return "${MarkdownLists.FOLDER}/${MarkdownLists.fileName(MarkdownLists.withoutListWord(listName))}"
  }

  private fun otherLists(vault: VaultFiles): String {
    val names = vault.listMarkdown(MarkdownLists.FOLDER).map { it.path.substringAfterLast('/').removeSuffix(".md") }
    return if (names.isEmpty()) "" else " The lists are: ${names.joinToString(", ")}."
  }

  private fun joinWords(items: List<String>): String =
    if (items.size == 1) items.single() else items.dropLast(1).joinToString(", ") + " and " + items.last()

  private companion object {
    const val NOTES_FOLDER = "Harness/Notes"
    const val CORE_PATH = "Harness/Core.md"
    const val CORE_HEADER = "# What I know about you\n\n"
    const val MAX_FACTS_CHARS = 1500
    const val MAX_RESULT_CHARS = 1500
    const val MAX_DAYS_BACK = 365L
    const val SEARCH_RESULTS = 5
    const val TITLE_WORDS = 5
  }
}
