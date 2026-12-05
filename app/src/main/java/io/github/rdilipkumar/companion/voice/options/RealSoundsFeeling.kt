package io.github.rdilipkumar.companion.voice.options

/**
 * The "Real sounds" switch in Settings: the model writes <sigh>, <laugh> or <breath>, and Supertonic
 * turns them into real sounds. To remove it, delete this file and its use in Speaker.kt,
 * Conversation.kt and SettingsScreen.kt.
 */
object RealSoundsFeeling {
  /** Added to the model's instructions when this is on. */
  const val PROMPT_HINT =
    " You can also make a real sound by writing exactly <sigh>, <laugh> or <breath> where one fits, but only " +
      "now and then. Never write any other tag, and never describe actions in words."

  // The sounds checked to work. The model also makes up its own, like <pause>, which must not be read out.
  private val knownSounds = setOf("sigh", "laugh", "breath")
  private val anyTag = Regex("""<(\w+)>\s*""")

  /** Keeps only the sounds that work, or none when the sounds are off or the voice can't make them. */
  fun prepare(text: String, soundsOn: Boolean): String =
    text.replace(anyTag) { match -> if (soundsOn && match.groupValues[1].lowercase() in knownSounds) match.value else "" }.trim()
}
