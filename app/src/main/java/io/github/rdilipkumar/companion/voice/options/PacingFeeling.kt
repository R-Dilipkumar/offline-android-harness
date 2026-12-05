package io.github.rdilipkumar.companion.voice.options

import io.github.rdilipkumar.companion.agent.Mood

/** How a sentence is played. */
data class SpeechStyle(val speed: Float, val pitch: Float, val volume: Float, val pauseAfterMs: Int) {
  companion object {
    val PLAIN = SpeechStyle(speed = 1f, pitch = 1f, volume = 1f, pauseAfterMs = 0)
  }
}

/**
 * The "Pauses and pacing" switch in Settings: slower and softer with longer pauses when sad, quicker
 * and brighter when excited. Works with every voice, because it changes how the audio is played.
 * To remove it, delete this file and its use in Speaker.kt and SettingsScreen.kt.
 */
object PacingFeeling {
  private const val EXTRA_PAUSE_AFTER_DOTS_MS = 250

  fun activate(mood: Mood, text: String): SpeechStyle {
    val style = when (mood) {
      Mood.SAD -> SpeechStyle(speed = 0.90f, pitch = 0.95f, volume = 0.85f, pauseAfterMs = 250)
      Mood.EXCITED -> SpeechStyle(speed = 1.10f, pitch = 1.07f, volume = 1f, pauseAfterMs = 40)
      Mood.CALM -> SpeechStyle(speed = 0.95f, pitch = 0.98f, volume = 0.9f, pauseAfterMs = 150)
      Mood.HAPPY -> SpeechStyle(speed = 1.04f, pitch = 1.03f, volume = 1f, pauseAfterMs = 60)
      Mood.PLAYFUL -> SpeechStyle(speed = 1.06f, pitch = 1.05f, volume = 1f, pauseAfterMs = 60)
      Mood.SERIOUS -> SpeechStyle(speed = 0.96f, pitch = 0.97f, volume = 0.95f, pauseAfterMs = 120)
      Mood.NEUTRAL -> SpeechStyle(speed = 1f, pitch = 1f, volume = 1f, pauseAfterMs = 60)
    }
    return when {
      // A comma just carries on: no added pause, or every comma feels like a long stop.
      text.endsWith(",") -> style.copy(pauseAfterMs = 0)
      // "Oh no..." is a thoughtful stop: give it a real pause.
      text.endsWith("...") || text.endsWith("…") -> style.copy(pauseAfterMs = style.pauseAfterMs + EXTRA_PAUSE_AFTER_DOTS_MS)
      else -> style
    }
  }
}
