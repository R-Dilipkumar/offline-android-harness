package io.github.rdilipkumar.companion.voice

/**
 * Takes the wake phrase out of what speech-to-text heard, along with anything said before it. The wake model has
 * already heard the phrase in this speech, but speech-to-text often mishears names ("Hey Johns" for "Hey Jarvis"),
 * so the phrase is found by its last word when it's spelt right, or else by its first word ("hey") plus as many
 * words as the phrase has.
 */
object WakePhrase {
  private val word = Regex("[A-Za-z0-9']+")
  private val greetings = setOf("hey", "hi", "hay", "a", "okay", "ok", "hello")
  private const val SEARCH_WORDS = 6
  private const val NAME_PREFIX = 6

  /** If neither end of the phrase is found, the whole text is the request. */
  fun remove(heard: String, phrase: String = WakeTokens.DEFAULT_PHRASE): String {
    val phraseWords = word.findAll(phrase.lowercase()).map { it.value }.toList()
    if (phraseWords.isEmpty()) return heard.trim()
    val words = word.findAll(heard).toList().take(SEARCH_WORDS + phraseWords.size)
    val last = phraseWords.last()
    val byName = words.indexOfFirst { it.value.lowercase().startsWith(last.take(NAME_PREFIX)) && it.value.length >= minOf(last.length, NAME_PREFIX) }
    val first = phraseWords.first()
    val byGreeting = words.take(3).indexOfFirst { it.value.lowercase() == first || (first in greetings && it.value.lowercase() in greetings) }
    val endWord = when {
      byName >= 0 && byName < SEARCH_WORDS -> byName
      byGreeting >= 0 -> byGreeting + phraseWords.size - 1
      else -> return heard.trim().replaceFirstChar { it.uppercase() }
    }
    if (endWord >= words.size) return ""
    val rest = heard.substring(words[endWord].range.last + 1).trimStart { !it.isLetterOrDigit() }
    return rest.trim().replaceFirstChar { it.uppercase() }
  }
}
