package io.github.rdilipkumar.companion.connectors.vault

import io.github.rdilipkumar.companion.agent.tools.ToolInputException

data class ListItem(val text: String, val done: Boolean)

object MarkdownLists {
  const val FOLDER = "Lists"

  private val itemLine = Regex("""^\s*[-*+]\s+\[([ xX])]\s+(.*)$""")

  fun fileName(listName: String): String {
    val cleaned = listName.filter { it.isLetterOrDigit() || it == ' ' || it == '-' || it == '_' }
      .trim().replace(Regex("\\s+"), " ")
    if (cleaned.isEmpty()) throw ToolInputException("the list needs a name made of letters or digits, got \"$listName\"")
    return cleaned.replaceFirstChar { it.uppercase() } + ".md"
  }

  fun closestName(wanted: String, existing: List<String>): String? {
    val key = nameKey(wanted)
    if (key.isEmpty()) return null
    existing.firstOrNull { nameKey(it) == key }?.let { return it }
    val close = existing.filter { name ->
      val other = nameKey(name)
      val shared = key.commonPrefixWith(other).length
      shared >= MIN_SHARED_START && shared >= SHARED_SHARE * minOf(key.length, other.length)
    }
    return close.singleOrNull()
  }

  fun withoutListWord(listName: String): String =
    listName.split(Regex("\\s+")).filter { it.lowercase() !in fillerWords }.joinToString(" ").ifBlank { listName }

  private const val MIN_SHARED_START = 5
  private const val SHARED_SHARE = 0.7

  private val fillerWords = setOf("list", "lists", "my", "the", "a")

  private fun nameKey(name: String): String =
    name.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() && it !in fillerWords }.joinToString("")

  fun items(markdown: String): List<ListItem> = markdown.lines().mapNotNull { line ->
    itemLine.matchEntire(line)?.let { ListItem(it.groupValues[2].trim(), it.groupValues[1] != " ") }
  }

  fun newList(title: String): String = "# $title\n\n"

  fun withItemsAdded(markdown: String, newItems: List<String>): Pair<String, List<String>> {
    val open = items(markdown).filter { !it.done }.map { it.text.lowercase() }.toMutableSet()
    val added = mutableListOf<String>()
    val text = StringBuilder(markdown)
    if (text.isNotEmpty() && !text.endsWith("\n")) text.append('\n')
    for (raw in newItems) {
      val item = raw.trim().replaceFirstChar { it.uppercase() }
      if (item.isEmpty() || item.lowercase() in open) continue
      text.append("- [ ] ").append(item).append('\n')
      open += item.lowercase()
      added += item
    }
    return text.toString() to added
  }

  fun withItemTicked(markdown: String, wanted: String): Pair<String, String> {
    val lines = markdown.lines()
    val target = wanted.trim().lowercase()
    val open = lines.withIndex().mapNotNull { (index, line) ->
      itemLine.matchEntire(line)?.takeIf { it.groupValues[1] == " " }?.let { index to it.groupValues[2].trim() }
    }
    val exact = open.filter { it.second.lowercase() == target }
    val partial = open.filter { target in it.second.lowercase() || it.second.lowercase() in target }
    val chosen = when {
      exact.size == 1 -> exact.single()
      exact.isEmpty() && partial.size == 1 -> partial.single()
      exact.isEmpty() && partial.isEmpty() -> throw ToolInputException("\"$wanted\" isn't an open item on this list")
      else -> throw ToolInputException("several items match \"$wanted\": ${(exact.ifEmpty { partial }).joinToString { it.second }}")
    }
    val updated = lines.toMutableList()
    updated[chosen.first] = updated[chosen.first].replaceFirst("[ ]", "[x]")
    return updated.joinToString("\n") to chosen.second
  }
}
