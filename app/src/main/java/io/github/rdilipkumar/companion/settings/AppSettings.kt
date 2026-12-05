package io.github.rdilipkumar.companion.settings

import android.content.Context
import io.github.rdilipkumar.companion.voice.options.ListenOptions
import io.github.rdilipkumar.companion.voice.options.VoiceOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The choices made in the Settings tab. They're kept across app restarts. */
class AppSettings(context: Context) {
  private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

  private val _voiceId = MutableStateFlow(VoiceOptions.byId(prefs.getString(KEY_VOICE, null)).id)
  val voiceId: StateFlow<String> = _voiceId.asStateFlow()

  private val _listenId = MutableStateFlow(ListenOptions.byId(prefs.getString(KEY_LISTEN, null)).id)
  val listenId: StateFlow<String> = _listenId.asStateFlow()

  private val _pacingOn = MutableStateFlow(prefs.getBoolean(KEY_PACING, true))
  val pacingOn: StateFlow<Boolean> = _pacingOn.asStateFlow()

  private val _realSoundsOn = MutableStateFlow(prefs.getBoolean(KEY_REAL_SOUNDS, true))
  val realSoundsOn: StateFlow<Boolean> = _realSoundsOn.asStateFlow()

  fun setVoice(id: String) {
    prefs.edit().putString(KEY_VOICE, id).apply()
    _voiceId.value = id
  }

  fun setListen(id: String) {
    prefs.edit().putString(KEY_LISTEN, id).apply()
    _listenId.value = id
  }

  fun setPacing(on: Boolean) {
    prefs.edit().putBoolean(KEY_PACING, on).apply()
    _pacingOn.value = on
  }

  fun setRealSounds(on: Boolean) {
    prefs.edit().putBoolean(KEY_REAL_SOUNDS, on).apply()
    _realSoundsOn.value = on
  }

  /** Real sounds only happen if they're switched on and the chosen voice can make them. */
  val realSoundsActive: Boolean get() = _realSoundsOn.value && VoiceOptions.byId(_voiceId.value).canMakeRealSounds

  private companion object {
    const val KEY_VOICE = "voice"
    const val KEY_LISTEN = "listen"
    const val KEY_PACING = "pacing"
    const val KEY_REAL_SOUNDS = "real_sounds"
  }
}
