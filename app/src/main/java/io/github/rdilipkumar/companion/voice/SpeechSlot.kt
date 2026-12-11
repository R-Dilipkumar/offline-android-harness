package io.github.rdilipkumar.companion.voice

/** The four jobs in hands-free voice, each with its own model. Models shows one section per job. */
enum class SpeechSlot(val title: String, val about: String) {
  WAKE_WORD("Wake word", "Listens for the phrase that starts hands-free talk. Tiny, always running while Listen is on."),
  DETECTOR("Speech detector", "Notices when you start and stop talking, so it knows when to listen."),
  LISTEN("Listening", "Turns your speech into text for the brain."),
  VOICE("Voice", "Speaks the brain's replies."),
}
