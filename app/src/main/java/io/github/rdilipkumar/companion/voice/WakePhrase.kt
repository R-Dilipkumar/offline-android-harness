package io.github.rdilipkumar.companion.voice

/** Takes the wake word out of what speech-to-text heard, along with anything said before it. */
object WakePhrase {
  private val phrase = Regex("""^.*?\b(?:(?:hey|hi|hay|a)\W+)?compan\w*\W*""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))

  /** If the wake word isn't in the text, speech-to-text misheard it: the whole text is the request. */
  fun remove(heard: String): String =
    heard.replaceFirst(phrase, "").trim().replaceFirstChar { it.uppercase() }
}
