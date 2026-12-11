package io.github.rdilipkumar.companion.voice.options

import java.io.File

/** A running voice: turns text into audio. */
interface VoiceEngine {
  val sampleRate: Int

  /** Does the slow first-time work now, so the first reply doesn't wait for it. */
  fun warmUp()

  /** Makes audio for [text] and passes it on in chunks. If [onChunk] returns false, it stops. */
  fun make(text: String, onChunk: (FloatArray) -> Boolean)

  fun release()
}

/**
 * One choice under Voice in Settings, with its own activate function. To remove a voice, delete its
 * file and its line in [VoiceOptions.all]. Nothing else refers to it.
 */
interface VoiceOption {
  val id: String
  val name: String
  val description: String
  val canMakeRealSounds: Boolean
  val partId: String

  fun activate(speechRoot: File): VoiceEngine
}

object VoiceOptions {
  private val builtIn: List<VoiceOption> = listOf(SupertonicVoiceOne, SupertonicVoiceTwo, PocketVoice)

  val all: List<VoiceOption> get() = builtIn + CustomSpeechModels.voiceOptions()

  fun byId(id: String?): VoiceOption = all.firstOrNull { it.id == id } ?: all.first()
}

/**
 * The speech library's native code finds its callback's invoke(float[]) by exact name and type, which
 * a plain Kotlin lambda doesn't have (the app aborts at the first chunk). A real class does. Kept in
 * proguard-rules.pro so R8 doesn't remove it.
 */
class AudioChunkCallback(private val onChunk: (FloatArray) -> Int) : (FloatArray) -> Int {
  override fun invoke(samples: FloatArray): Int = onChunk(samples)
}
