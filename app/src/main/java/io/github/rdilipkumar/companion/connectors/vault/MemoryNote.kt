package io.github.rdilipkumar.companion.connectors.vault

/**
 * The one memory note the model always sees: `Harness/Memory.md`, plain Markdown with a heading per section
 * and one `- ` line per memory. People can edit it in Obsidian; anything outside the known sections is kept.
 */
object MemoryNote {
  const val PATH = "Harness/Memory.md"
  const val OLD_FACTS_PATH = "Harness/Core.md"
  const val TITLE = "# Memory"
  const val OTHER = "Other"
  val SECTIONS = listOf("About you", "People", "Preferences", "Places", "Dates", "Projects", OTHER)

  data class Line(val section: String, val text: String)

  fun empty(): String = buildString {
    append(TITLE).append("\n\nWhat the assistant remembers about you. Edit or delete any line; it reads this note in every chat.\n")
    SECTIONS.forEach { append("\n## ").append(it).append("\n") }
  }

  fun lines(note: String): List<Line> {
    var section = OTHER
    return note.lines().mapNotNull { raw ->
      val line = raw.trimEnd()
      when {
        line.startsWith("## ") -> {
          section = line.removePrefix("## ").trim()
          null
        }
        line.startsWith("- ") && line.length > 2 -> Line(section, line.removePrefix("- ").trim())
        else -> null
      }
    }
  }

  /** The section a model's choice names, matched loosely; unknown ones go to Other. */
  fun section(said: String?): String {
    val key = said?.trim()?.lowercase().orEmpty()
    if (key.isEmpty()) return OTHER
    return SECTIONS.firstOrNull { it.lowercase() == key }
      ?: SECTIONS.firstOrNull { key in it.lowercase() || it.lowercase().removePrefix("about ") in key }
      ?: OTHER
  }

  /** "The user's favourite colour is teal" and "My favorite color is blue" both have the subject "favourite colour". */
  fun subject(fact: String): String {
    val text = fact.lowercase().replace(Regex("\\(\\d{4}-\\d{2}-\\d{2}\\)\\s*$"), "").trim().trimEnd('.')
    val head = Regex("^(.+?)\\s+(is|are|was|were|=|:)\\s+").find(text)?.groupValues?.get(1) ?: return ""
    return head
      .replace(Regex("^(the user's|the user|user's|my|your|his|her|their)\\s+"), "")
      .replace("favorite", "favourite").replace("color", "colour")
      .trim()
  }

  /** Adds [fact] under [section], replacing a line about the same subject. Returns the new note and the line it replaced. */
  fun withFact(note: String, section: String, fact: String, date: String): Pair<String, String?> {
    val clean = fact.replace(Regex("\\s+"), " ").trim().trimEnd('.')
    val newLine = "- $clean ($date)"
    val subject = subject(clean)
    val lines = note.lines().toMutableList()
    if (subject.isNotEmpty()) {
      val same = lines.indexOfFirst { it.startsWith("- ") && subject(it.removePrefix("- ")) == subject }
      if (same >= 0) {
        val old = lines[same].removePrefix("- ")
        if (old.substringBeforeLast(" (").trimEnd('.').equals(clean, ignoreCase = true)) return note to old
        lines[same] = newLine
        return lines.joinToString("\n") to old
      }
    }
    if (lines.any { it.startsWith("- ") && it.removePrefix("- ").substringBeforeLast(" (").equals(clean, ignoreCase = true) }) {
      return note to clean
    }
    var heading = lines.indexOfFirst { it.trim() == "## $section" }
    if (heading < 0) {
      while (lines.isNotEmpty() && lines.last().isBlank()) lines.removeAt(lines.lastIndex)
      lines += listOf("", "## $section")
      heading = lines.lastIndex
    }
    var insertAt = heading + 1
    while (insertAt < lines.size && !lines[insertAt].startsWith("## ")) insertAt++
    while (insertAt > heading + 1 && lines[insertAt - 1].isBlank()) insertAt--
    lines.add(insertAt, newLine)
    return lines.joinToString("\n").let { if (it.endsWith("\n")) it else "$it\n" } to null
  }

  /** Removes every line about [subjectOrText]. Returns the new note and the lines removed. */
  fun without(note: String, subjectOrText: String): Pair<String, List<String>> {
    val wanted = subjectOrText.lowercase().trim().replace("favorite", "favourite").replace("color", "colour")
    val removed = mutableListOf<String>()
    val kept = note.lines().filter { line ->
      if (!line.startsWith("- ")) return@filter true
      val text = line.removePrefix("- ")
      val match = subject(text) == wanted || text.lowercase() == wanted || text.substringBeforeLast(" (").lowercase() == wanted
      if (match) removed += text
      !match
    }
    return kept.joinToString("\n") to removed
  }

  /** The note as the model reads it: only sections with lines, newest kept when it's too long. */
  fun forPrompt(note: String, maxChars: Int): String? {
    val all = lines(note)
    if (all.isEmpty()) return null
    val kept = mutableListOf<Line>()
    var length = 0
    for (line in all.asReversed()) {
      if (length + line.text.length + 3 > maxChars) break
      kept += line
      length += line.text.length + 3
    }
    return buildString {
      append("What you remember about the user (from their memory note):")
      kept.asReversed().groupBy { it.section }.forEach { (section, lines) ->
        append("\n").append(section).append(":")
        lines.forEach { append("\n- ").append(it.text) }
      }
    }
  }

  /** Builds the first Memory.md, moving the facts from the old Core.md into Other. */
  fun migrated(oldFacts: String?): String {
    val facts = oldFacts?.lines()?.filter { it.startsWith("- ") }.orEmpty()
    if (facts.isEmpty()) return empty()
    val lines = empty().lines().toMutableList()
    val other = lines.indexOf("## $OTHER")
    lines.addAll(other + 1, facts)
    return lines.joinToString("\n")
  }
}
