package io.github.rdilipkumar.companion.settings

import android.content.Context
import io.github.rdilipkumar.companion.llm.DEFAULT_TEMPERATURE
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

  private val _vaultUri = MutableStateFlow(prefs.getString(KEY_VAULT_URI, null))
  val vaultUri: StateFlow<String?> = _vaultUri.asStateFlow()

  fun setVaultUri(uri: String) {
    prefs.edit().putString(KEY_VAULT_URI, uri).apply()
    _vaultUri.value = uri
  }

  private val _panelOn = MutableStateFlow(prefs.getBoolean(KEY_PANEL, true))
  val panelOn: StateFlow<Boolean> = _panelOn.asStateFlow()

  fun setPanelOn(on: Boolean) {
    prefs.edit().putBoolean(KEY_PANEL, on).apply()
    _panelOn.value = on
  }

  private val _askFirst = MutableStateFlow(prefs.getBoolean(KEY_ASK_FIRST, true))
  val askFirst: StateFlow<Boolean> = _askFirst.asStateFlow()

  fun setAskFirst(on: Boolean) {
    prefs.edit().putBoolean(KEY_ASK_FIRST, on).apply()
    _askFirst.value = on
  }

  private val _developerUnlocked = MutableStateFlow(prefs.getBoolean(KEY_DEVELOPER, false))
  val developerUnlocked: StateFlow<Boolean> = _developerUnlocked.asStateFlow()

  fun setDeveloperUnlocked(on: Boolean) {
    prefs.edit().putBoolean(KEY_DEVELOPER, on).apply()
    _developerUnlocked.value = on
  }

  private val _customInstructions = MutableStateFlow(prefs.getString(KEY_INSTRUCTIONS, null))
  val customInstructions: StateFlow<String?> = _customInstructions.asStateFlow()

  fun setCustomInstructions(text: String?) {
    prefs.edit().apply { if (text == null) remove(KEY_INSTRUCTIONS) else putString(KEY_INSTRUCTIONS, text) }.apply()
    _customInstructions.value = text
  }

  private val _temperature = MutableStateFlow(prefs.getFloat(KEY_TEMPERATURE, DEFAULT_TEMPERATURE))
  val temperature: StateFlow<Float> = _temperature.asStateFlow()

  fun setTemperature(value: Float) {
    prefs.edit().putFloat(KEY_TEMPERATURE, value).apply()
    _temperature.value = value
  }

  private val _maxToolSteps = MutableStateFlow(prefs.getInt(KEY_MAX_STEPS, DEFAULT_MAX_TOOL_STEPS))
  val maxToolSteps: StateFlow<Int> = _maxToolSteps.asStateFlow()

  fun setMaxToolSteps(value: Int) {
    prefs.edit().putInt(KEY_MAX_STEPS, value).apply()
    _maxToolSteps.value = value
  }

  private val _showTouches = MutableStateFlow(prefs.getBoolean(KEY_SHOW_TOUCHES, true))
  val showTouches: StateFlow<Boolean> = _showTouches.asStateFlow()

  fun setShowTouches(on: Boolean) {
    prefs.edit().putBoolean(KEY_SHOW_TOUCHES, on).apply()
    _showTouches.value = on
  }

  private val _connectorChoices = MutableStateFlow(readConnectorChoices())
  val connectorChoices: StateFlow<Map<String, Boolean>> = _connectorChoices.asStateFlow()

  fun isConnectorOn(id: String, onByDefault: Boolean): Boolean = _connectorChoices.value[id] ?: onByDefault

  fun setConnectorOn(id: String, on: Boolean) {
    prefs.edit().putBoolean(KEY_CONNECTOR_PREFIX + id, on).apply()
    _connectorChoices.value = _connectorChoices.value + (id to on)
  }

  private fun readConnectorChoices(): Map<String, Boolean> =
    prefs.all.entries
      .filter { it.key.startsWith(KEY_CONNECTOR_PREFIX) && it.value is Boolean }
      .associate { it.key.removePrefix(KEY_CONNECTOR_PREFIX) to (it.value as Boolean) }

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
    const val KEY_CONNECTOR_PREFIX = "connector_"
    const val KEY_VAULT_URI = "vault_uri"
    const val KEY_PANEL = "floating_panel"
    const val KEY_ASK_FIRST = "ask_first"
    const val KEY_SHOW_TOUCHES = "show_touches"
    const val KEY_DEVELOPER = "developer_settings"
    const val KEY_INSTRUCTIONS = "custom_instructions"
    const val KEY_TEMPERATURE = "temperature"
    const val KEY_MAX_STEPS = "max_tool_steps"
    const val DEFAULT_MAX_TOOL_STEPS = 10
  }
}
