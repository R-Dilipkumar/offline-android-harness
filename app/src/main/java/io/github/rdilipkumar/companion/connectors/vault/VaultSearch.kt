package io.github.rdilipkumar.companion.connectors.vault

data class SearchHit(val path: String, val heading: String, val snippet: String)

interface VaultSearch {
  suspend fun search(vault: VaultFiles, query: String, limit: Int): List<SearchHit>
}

object SearchWords {
  private const val MAX_WORDS = 8

  private val stopWords = setOf(
    "a", "an", "the", "and", "or", "of", "to", "in", "on", "at", "for", "with", "about", "is", "are", "was",
    "were", "be", "it", "this", "that", "what", "which", "who", "when", "where", "how", "did", "do", "does",
    "i", "me", "my", "you", "your", "we", "our", "he", "she", "they", "them", "his", "her", "their", "from",
    "any", "some", "there", "have", "has", "had", "tell", "find", "search", "notes", "note",
    "write", "wrote", "written", "say", "said", "told", "remember", "know", "anything", "something", "ever",
  )

  fun of(query: String): List<String> =
    Regex("""[\p{L}\p{N}]+""").findAll(query.lowercase())
      .map { it.value }
      .filter { it.length >= 2 && it !in stopWords }
      .distinct()
      .take(MAX_WORDS)
      .toList()

  fun ftsQuery(query: String): String? = of(query).takeIf { it.isNotEmpty() }?.joinToString(" OR ") { "\"$it\"*" }
}
