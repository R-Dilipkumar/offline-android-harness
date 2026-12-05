package io.github.rdilipkumar.companion.voice

import io.github.rdilipkumar.companion.agent.Mood

data class SpokenSentence(val text: String, val mood: Mood)

/**
 * Cuts the reply into sentences as it's written, so the voice can start before the model finishes.
 * Reads mood tags and removes what a voice can't say (markdown, emoji).
 */
class SentenceSplitter {
  private val buffer = StringBuilder()
  private var mood = Mood.NEUTRAL
  private var saidAnything = false

  fun add(piece: String): List<SpokenSentence> {
    buffer.append(piece)
    return takeSentences(atEnd = false)
  }

  /** Call when the reply has ended, to get whatever is left. */
  fun finish(): List<SpokenSentence> = takeSentences(atEnd = true)

  private fun takeSentences(atEnd: Boolean): List<SpokenSentence> {
    val sentences = mutableListOf<SpokenSentence>()
    while (true) {
      if (!readLeadingTag(atEnd)) break
      val end = findSentenceEnd() ?: if (atEnd && buffer.isNotBlank()) buffer.length else break
      val text = clean(buffer.substring(0, end))
      val sentenceMood = mood
      buffer.delete(0, end)
      if (text.isNotEmpty()) {
        sentences += SpokenSentence(text, sentenceMood)
        saidAnything = true
      }
    }
    return sentences
  }

  // Returns false if the buffer starts with a tag that isn't finished yet, so it's too soon to go on.
  private fun readLeadingTag(atEnd: Boolean): Boolean {
    while (true) {
      val start = buffer.indexOfFirst { !it.isWhitespace() }
      if (start < 0 || buffer[start] != '[') return true
      val close = buffer.indexOf("]", start)
      if (close < 0) return atEnd || buffer.length - start > MAX_TAG_CHARS
      Mood.fromTag(buffer.substring(start + 1, close))?.let { mood = it }
      buffer.delete(0, close + 1)
    }
  }

  // Index just after the next sentence, or null if there isn't a whole one yet.
  private fun findSentenceEnd(): Int? {
    var i = 0
    while (i < buffer.length) {
      val c = buffer[i]
      if (c == '\n' && buffer.substring(0, i).isNotBlank()) return i + 1
      if (c in SENTENCE_ENDS) {
        var after = i + 1
        while (after < buffer.length && buffer[after] in CLOSERS) after++
        // A sentence ends at a space: the next piece could still turn "3." into "3.5".
        if (after < buffer.length && buffer[after].isWhitespace() && !isAbbreviation(i) && clean(buffer.substring(0, after)).length >= MIN_SENTENCE_CHARS) {
          return after
        }
      }
      i++
    }
    return longClauseEnd()
  }

  // Don't make a long sentence wait for its full stop: the voice can start at a comma. Sooner for the
  // first one, because that's the wait you notice.
  private fun longClauseEnd(): Int? {
    if (buffer.length < (if (saidAnything) LONG_CLAUSE_CHARS else FIRST_CLAUSE_CHARS)) return null
    val comma = buffer.lastIndexOf(", ")
    return if (comma >= MIN_SENTENCE_CHARS) comma + 1 else null
  }

  private fun isAbbreviation(dotIndex: Int): Boolean {
    if (buffer[dotIndex] != '.') return false
    val word = buffer.substring(0, dotIndex).takeLastWhile { it.isLetter() }
    return word.length == 1 || word.lowercase() in ABBREVIATIONS
  }

  private fun clean(text: String): String =
    StageDirections.normalize(text)
      .replace(ANY_TAG, "")
      .replace(UNFINISHED_TAG, "")
      .filter { it !in MARKDOWN && !isEmojiPart(it) }
      .replace(WHITESPACE, " ")
      .trim()
      .takeIf { text -> text.any { it.isLetterOrDigit() } }
      .orEmpty()

  private fun isEmojiPart(c: Char): Boolean =
    c.isSurrogate() || Character.getType(c) == Character.OTHER_SYMBOL.toInt() || c == '️'

  private companion object {
    const val MAX_TAG_CHARS = 16
    const val MIN_SENTENCE_CHARS = 5
    const val LONG_CLAUSE_CHARS = 140  // whole sentences sound more natural; only a very long one gets cut
    const val FIRST_CLAUSE_CHARS = 24
    const val SENTENCE_ENDS = ".!?…"
    const val CLOSERS = "\"')”’"
    const val MARKDOWN = "*_#`~"
    val ABBREVIATIONS = setOf("mr", "mrs", "ms", "dr", "st", "vs", "etc", "eg", "ie", "prof", "sr", "jr")
    val ANY_TAG = Regex("""\[\w*]""")
    val UNFINISHED_TAG = Regex("""\[\w*$""")
    val WHITESPACE = Regex("""\s+""")
  }
}
