package io.github.rdilipkumar.companion.connectors.vault

import io.github.rdilipkumar.companion.agent.ChangeRecorder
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
  /** Called after the memory note changed, so the model's instructions can be read again. */
  private val memoryChanged: () -> Unit = {},
  /** Where each change to a list, note or the memory note is logged, with the lines it removed and added. */
  private val changes: ChangeRecorder = ChangeRecorder.NONE,
  /** Whether each chat is written to a diary file. Off unless the user switches it on. */
  private val keepDiary: () -> Boolean = { false },
) : Connector {
  override val id = "vault"
  override val title = "Notes and lists"
  override val description =
    "Keeps your lists, notes and facts, writes a diary of your chats with one file per day, and searches all of it. " +
      "They're plain text files in the app's own Memory folder, or in your Obsidian vault if you choose one in Settings. " +
      "Everything stays on this phone."
  override val onByDefault = true

  override val tools = listOf(
    Tool(VaultTools.list) { list(it) },
    Tool(VaultTools.note) { note(it) },
    Tool(VaultTools.memory) { if (it.action(VaultTools.memoryActions) == "save") saveFact(it) else forgetFact(it.renamed("fact" to "about")) },
    Tool(VaultTools.readDiary) { logRead(it) },
    Tool(VaultTools.searchNotes) { memorySearch(it) },
  )

  private suspend fun list(arguments: ToolArguments): String = when (arguments.action(VaultTools.listActions)) {
    "add" -> if (arguments.textList("items").isEmpty()) throw ToolInputException("items is missing") else listAdd(arguments)
    "read" -> listRead(arguments)
    else -> listCheck(arguments.textListOrEmpty("items").firstOrNull()?.let { arguments.with("item", it) } ?: arguments)
  }

  private suspend fun note(arguments: ToolArguments): String =
    if (arguments.action(VaultTools.noteActions) == "read") noteRead(arguments) else noteWrite(arguments)


  override suspend fun promptAddition(): String = VaultTools.GUIDE

  override suspend fun memoryNote(): String? = withContext(Dispatchers.IO) {
    val vault = openVault() ?: return@withContext null
    try {
      MemoryNote.forPrompt(readMemory(vault), MAX_FACTS_CHARS)
    } catch (e: IOException) {
      throw IOException("The memory note couldn't be read: ${e.message}", e)
    }
  }

  /** The memory note, made on first use from the facts in the old Core.md. */
  fun readMemory(vault: VaultFiles): String =
    vault.readText(MemoryNote.PATH) ?: MemoryNote.migrated(vault.readText(MemoryNote.OLD_FACTS_PATH)).also {
      vault.writeText(MemoryNote.PATH, it)
    }

  /** Saves the note the user edited by hand. */
  suspend fun writeMemory(text: String) = withContext(Dispatchers.IO) {
    val vault = openVault() ?: throw noVault()
    vault.writeText(MemoryNote.PATH, text.trimEnd() + "\n")
    memoryChanged()
  }

  suspend fun memoryText(): String? = withContext(Dispatchers.IO) { openVault()?.let { readMemory(it) } }

  override suspend fun onReplyFinished(request: String, reply: String, actions: List<String>) = withContext(Dispatchers.IO) {
    if (!keepDiary()) return@withContext
    val vault = openVault() ?: return@withContext
    val now = java.time.LocalDateTime.now(clock)
    val path = DailyLog.path(now.toLocalDate())
    val before = vault.readText(path)
    vault.replaceText(path, before, (before ?: DailyLog.header(now.toLocalDate())) + DailyLog.entry(now.toLocalTime(), request, actions, reply))
  }

  private suspend fun listAdd(arguments: ToolArguments): String = withVault { vault ->
    val name = arguments.text("list")
    val path = listPath(vault, name)
    val title = path.substringAfterLast('/').removeSuffix(".md")
    val stored = vault.readText(path)
    val (after, added) = MarkdownLists.withItemsAdded(stored ?: MarkdownLists.newList(title), arguments.textList("items"))
    if (added.isEmpty()) return@withVault "All of that was already on $title."
    save(vault, "list", path, stored, after)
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
    save(vault, "list", path, text, after)
    "Ticked off $ticked on $title."
  }

  private suspend fun noteWrite(arguments: ToolArguments): String = withVault { vault ->
    val text = arguments.text("text")
    val fileName = MarkdownLists.fileName(arguments.textOrNull("title") ?: titleFrom(text))
    val title = fileName.removeSuffix(".md")
    val path = "$NOTES_FOLDER/$fileName"
    val before = vault.readText(path)
    if (before == null) {
      save(vault, "note", path, null, "# $title\n\n$text\n")
      "Saved a note called $title."
    } else {
      save(vault, "note", path, before, before.trimEnd() + "\n\n" + text + "\n")
      "Added to the note called $title."
    }
  }

  private suspend fun noteRead(arguments: ToolArguments): String = withVault { vault ->
    val wanted = arguments.text("title")
    val paths = vault.listMarkdown().map { it.path }.filterNot { it.startsWith(DailyLog.FOLDER) }
    val names = paths.map { it.substringAfterLast('/').removeSuffix(".md") }
    val name = MarkdownLists.closestName(wanted, names)
      ?: throw ToolFailure("There's no note called $wanted. Try search_notes to look for it by its words.")
    val path = paths[names.indexOf(name)]
    val text = vault.readText(path)?.trim().orEmpty()
    if (text.isEmpty()) return@withVault "$name is empty."
    "$path:\n" + if (text.length > MAX_RESULT_CHARS) text.take(MAX_RESULT_CHARS) + "…" else text
  }

  private suspend fun saveFact(arguments: ToolArguments): String = withVault { vault ->
    val fact = arguments.text("fact")
    val section = MemoryNote.section(arguments.textOrNull("section"))
    val today = LocalDate.now(clock).format(DateTimeFormatter.ISO_LOCAL_DATE)
    val before = readMemory(vault)
    val (after, replaced) = MemoryNote.withFact(before, section, fact, today)
    if (after == before) return@withVault "That was already saved."
    save(vault, "memory", MemoryNote.PATH, before, after)
    memoryChanged()
    val clean = fact.replace(Regex("\\s+"), " ").trim().trimEnd('.')
    if (replaced != null) "Saved: $clean (it replaced: $replaced)" else "Saved: $clean"
  }

  private suspend fun forgetFact(arguments: ToolArguments): String = withVault { vault ->
    val about = arguments.text("about")
    val before = readMemory(vault)
    val (after, removed) = MemoryNote.without(before, about)
    if (removed.isEmpty()) return@withVault "Nothing in the memory note is about $about."
    save(vault, "memory", MemoryNote.PATH, before, after)
    memoryChanged()
    "Forgot: ${removed.joinToString("; ")}"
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

  /** Writes [after] if the file still holds [before], and logs the lines it removed and added. */
  private suspend fun save(vault: VaultFiles, tool: String, path: String, before: String?, after: String) {
    vault.replaceText(path, before, after)
    val (removed, added) = lineChanges(before, after)
    changes.change(tool, "${vault.name}/$path", removed, added)
  }

  private suspend fun withVault(work: suspend (VaultFiles) -> String): String = withContext(Dispatchers.IO) {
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

  companion object {
    /** The lines [before] lost and the lines [after] gained, in words for the log. */
    fun lineChanges(before: String?, after: String): Pair<String, String> {
      val old = before?.lines().orEmpty().filter { it.isNotBlank() }
      val new = after.lines().filter { it.isNotBlank() }
      val removed = old.filter { it !in new }.joinToString("\n")
      val added = new.filter { it !in old }.joinToString("\n")
      return (if (before == null) "(new file)" else removed.ifEmpty { "(nothing removed)" }) to added.ifEmpty { "(nothing added)" }
    }

    private const val NOTES_FOLDER = "Harness/Notes"
    private const val MAX_FACTS_CHARS = 1500
    private const val MAX_RESULT_CHARS = 1500
    private const val MAX_DAYS_BACK = 365L
    private const val SEARCH_RESULTS = 5
    private const val TITLE_WORDS = 5
  }
}
