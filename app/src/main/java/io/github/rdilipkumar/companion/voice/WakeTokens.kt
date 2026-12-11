package io.github.rdilipkumar.companion.voice

import java.io.File

/**
 * Spells a wake phrase in a wake-word model's own word pieces, read from its tokens.txt, so any phrase can be the
 * wake word. Longest match from the left gave the same pieces as the model's own splitter (bpe.model) for every
 * phrase tried (bench, 2026-12-12).
 */
object WakeTokens {
  const val DEFAULT_PHRASE = "Hey Companion"
  private const val WORD_START = "▁"

  fun read(tokensFile: File): Set<String> =
    tokensFile.readLines().mapNotNull { it.trim().split(' ').firstOrNull()?.takeIf(String::isNotEmpty) }.toSet()

  /** The pieces for [phrase], or null when a letter can't be spelt with [tokens]. */
  fun split(phrase: String, tokens: Set<String>): List<String>? {
    val words = phrase.uppercase().split(Regex("[^A-Z0-9']+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return null
    val pieces = mutableListOf<String>()
    for (word in words) {
      val text = WORD_START + word
      var start = 0
      while (start < text.length) {
        val end = (text.length downTo start + 1).firstOrNull { text.substring(start, it) in tokens } ?: return null
        pieces += text.substring(start, end)
        start = end
      }
    }
    return pieces
  }

  /** One line of a keywords file: the pieces and a label. */
  fun keywordsLine(phrase: String, tokens: Set<String>): String? =
    split(phrase, tokens)?.let { pieces ->
      pieces.joinToString(" ") + " @" + phrase.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_') + "\n"
    }
}
