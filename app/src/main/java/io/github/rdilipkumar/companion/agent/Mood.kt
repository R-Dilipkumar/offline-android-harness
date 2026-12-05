package io.github.rdilipkumar.companion.agent

/** How a sentence should sound. The model picks one with a tag like [happy] at the start of its reply. */
enum class Mood {
  NEUTRAL, HAPPY, SAD, CALM, EXCITED, PLAYFUL, SERIOUS;

  companion object {
    fun fromTag(tag: String): Mood? = entries.firstOrNull { it.name.equals(tag, ignoreCase = true) }
  }
}

object MoodTags {
  private val anyTag = Regex("""(\[\w*]|<[^<>]{1,40}>)\s*""")
  private val unfinishedTag = Regex("""(\[\w*|<[^<>]{0,40})$""")

  /** The reply as a person should read it, including while it's still being written. */
  fun strip(text: String): String = text.replace(anyTag, "").replace(unfinishedTag, "")
}
