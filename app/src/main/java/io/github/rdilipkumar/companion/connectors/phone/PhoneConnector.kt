package io.github.rdilipkumar.companion.connectors.phone

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.PowerManager
import android.view.KeyEvent
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.connectors.apps.AppMatch
import io.github.rdilipkumar.companion.connectors.apps.AppNameMatcher
import io.github.rdilipkumar.companion.connectors.apps.InstalledApp
import java.util.Locale
import kotlinx.coroutines.delay

class PhoneConnector(private val context: Context) : Connector {
  override val id = "phone"
  override val title = "Phone settings"
  override val description =
    "Switches Do Not Disturb, Wi-Fi, Bluetooth, battery saver, NFC and other settings, sets the screen timeout, plays, " +
      "pauses or skips music, and fully closes apps. Volume, music and the flashlight work by themselves; the rest " +
      "need Shizuku (see Shizuku below)."
  override val onByDefault = true

  override val tools = listOf(
    Tool(PhoneTools.phoneSetting) { change(it) },
    Tool(PhoneTools.media) { media(it) },
    Tool(PhoneTools.closeApp) { close(it) },
  )

  private suspend fun change(arguments: ToolArguments): String {
    val setting = arguments.text("setting").lowercase().replace(' ', '_').replace('-', '_')
    val words = PhoneTools.settingWords(setting)
    return when (val value = PhoneTools.value(setting, arguments.text("value"))) {
      is SettingValue.Switch -> {
        switch(setting, value.on)
        "Turned $words ${if (value.on) "on" else "off"}."
      }
      is SettingValue.Percent -> "Set $words to ${setLevel(setting, value.percent)}%."
      is SettingValue.Step -> {
        val now = currentLevel(setting)
        val wanted = (now + if (value.up) PhoneTools.STEP_PERCENT else -PhoneTools.STEP_PERCENT).coerceIn(0, 100)
        "Turned $words ${if (value.up) "up" else "down"} to ${setLevel(setting, wanted)}%."
      }
      is SettingValue.Duration -> {
        shell("settings", "put", "system", "screen_off_timeout", value.ms.toString())
        "Set $words to ${describeTime(value.ms)}."
      }
    }
  }

  private fun describeTime(ms: Long): String =
    if (ms % 60_000L == 0L) "${ms / 60_000L} minute${if (ms == 60_000L) "" else "s"}" else "${ms / 1000L} seconds"

  private suspend fun switch(setting: String, on: Boolean) {
    when (setting) {
      "flashlight" -> torch(on)
      "do_not_disturb" -> {
        shell("cmd", "notification", "set_dnd", if (on) "priority" else "off")
        val mode = shell("settings", "get", "global", "zen_mode").trim()
        if (mode.isEmpty() || (mode != "0") != on) {
          throw ToolFailure("Android didn't switch Do Not Disturb ${if (on) "on" else "off"} (zen_mode is \"$mode\").")
        }
      }
      "wifi" -> shell("cmd", "wifi", "set-wifi-enabled", if (on) "enabled" else "disabled")
      "bluetooth" -> shell("cmd", "bluetooth_manager", if (on) "enable" else "disable")
      "airplane_mode" -> shell("cmd", "connectivity", "airplane-mode", if (on) "enable" else "disable")
      "mobile_data" -> shell("svc", "data", if (on) "enable" else "disable")
      "dark_mode" -> shell("cmd", "uimode", "night", if (on) "yes" else "no")
      "auto_rotate" -> shell("settings", "put", "system", "accelerometer_rotation", if (on) "1" else "0")
      "location" -> shell("cmd", "location", "set-location-enabled", if (on) "true" else "false")
      "battery_saver" -> {
        shell("cmd", "power", "set-mode", if (on) "1" else "0")
        if (context.getSystemService(PowerManager::class.java).isPowerSaveMode != on) {
          val charging = context.getSystemService(BatteryManager::class.java).isCharging
          throw ToolFailure(
            "Android didn't turn battery saver ${if (on) "on" else "off"}" +
              if (on && charging) ", because it can't be on while the phone is charging." else ".",
          )
        }
      }
      "nfc" -> {
        val nfc = NfcAdapter.getDefaultAdapter(context) ?: throw ToolFailure("This phone has no NFC.")
        // HyperOS 3 kills `svc nfc` (exit 137) and refuses `cmd nfc`, so name the page that still works.
        val result = ShizukuShell.run(context, "svc", "nfc", if (on) "enable" else "disable")
        if (result.exitCode != 0) {
          throw ToolFailure("This phone doesn't let apps switch NFC (exit code ${result.exitCode}). Open the NFC settings page with open_settings instead.")
        }
        if (!stateBecomes { nfc.isEnabled == on }) throw ToolFailure("Android didn't switch NFC ${if (on) "on" else "off"}.")
      }
    }
  }

  private suspend fun stateBecomes(test: () -> Boolean): Boolean {
    repeat(STATE_CHECKS) {
      if (test()) return true
      delay(STATE_CHECK_MS)
    }
    return test()
  }

  private suspend fun setLevel(setting: String, percent: Int): Int = when (setting) {
    "volume" -> setVolume(percent)
    else -> {
      shell("settings", "put", "system", "screen_brightness_mode", "0")
      shell("cmd", "display", "set-brightness", String.format(Locale.ROOT, "%.2f", percent / 100.0))
      percent
    }
  }

  private suspend fun currentLevel(setting: String): Int = when (setting) {
    "volume" -> {
      val audio = context.getSystemService(AudioManager::class.java)
      audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    }
    else -> {
      val raw = shell("settings", "get", "system", "screen_brightness").trim().toIntOrNull()
      if (raw == null || raw !in 0..MAX_BRIGHTNESS_SETTING) throw ToolFailure("This phone's brightness level can't be read, so ask for a percent instead.")
      raw * 100 / MAX_BRIGHTNESS_SETTING
    }
  }

  private fun setVolume(percent: Int): Int {
    val audio = context.getSystemService(AudioManager::class.java)
    val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    try {
      audio.setStreamVolume(AudioManager.STREAM_MUSIC, (percent * max + 50) / 100, 0)
    } catch (e: SecurityException) {
      throw ToolFailure("Android didn't allow the volume change: ${e.message}", e)
    }
    return audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / max
  }

  private fun torch(on: Boolean) {
    val camera = context.getSystemService(CameraManager::class.java)
    try {
      val id = camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        ?: throw ToolFailure("This phone has no flashlight.")
      camera.setTorchMode(id, on)
    } catch (e: CameraAccessException) {
      throw ToolFailure("The flashlight couldn't be switched: ${e.message}", e)
    }
  }

  private suspend fun media(arguments: ToolArguments): String {
    val audio = context.getSystemService(AudioManager::class.java)
    val action = when (val said = arguments.text("action").lowercase().replace(' ', '_')) {
      "play", "resume", "start" -> "play"
      "pause", "stop" -> "pause"
      "next", "skip", "next_track" -> "next"
      "previous", "prev", "back", "previous_track" -> "previous"
      "play_pause", "toggle" -> if (audio.isMusicActive) "pause" else "play"
      else -> throw ToolInputException("action must be one of ${PhoneTools.mediaActions.joinToString()}, got \"$said\"")
    }
    if (action == "pause" && !audio.isMusicActive) return "Nothing is playing."
    if (action == "play" && audio.isMusicActive) return "Something is already playing."
    val keyCode = when (action) {
      "play" -> KeyEvent.KEYCODE_MEDIA_PLAY
      "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE
      "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
      else -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
    }
    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
    audio.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
    return when (action) {
      "pause" -> if (musicBecomes(audio, active = false)) "Paused." else throw ToolFailure("The media app didn't pause.")
      "play" -> if (musicBecomes(audio, active = true)) "Playing." else throw ToolFailure("Nothing started playing. A music app may need to be opened first.")
      "next" -> "Asked the media app for the next track."
      else -> "Asked the media app for the previous track."
    }
  }

  private suspend fun musicBecomes(audio: AudioManager, active: Boolean): Boolean {
    repeat(STATE_CHECKS) {
      if (audio.isMusicActive == active) return true
      delay(STATE_CHECK_MS)
    }
    return audio.isMusicActive == active
  }

  private suspend fun close(arguments: ToolArguments): String {
    val spoken = arguments.text("name")
    val app = when (val match = AppNameMatcher.match(spoken, installedApps())) {
      is AppMatch.Found -> match.app
      is AppMatch.Several -> throw ToolFailure("Several apps match \"$spoken\": ${match.apps.joinToString { it.label }}. Ask the user which one.")
      AppMatch.None -> throw ToolFailure("No app called \"$spoken\" is installed.")
    }
    if (app.packageName in protectedPackages()) throw ToolFailure("${app.label} keeps the phone or this app working, so it won't be closed.")
    shell("am", "force-stop", app.packageName)
    return "Closed ${app.label}."
  }

  private suspend fun shell(vararg command: String): String {
    val result = ShizukuShell.run(context, *command)
    if (result.exitCode != 0) {
      val message = result.output.take(200).trim().ifEmpty { "no message" }
      throw ToolFailure("${command.joinToString(" ")} failed (exit code ${result.exitCode}): $message")
    }
    return result.output
  }

  @Suppress("DEPRECATION")
  private fun installedApps(): List<InstalledApp> {
    val packageManager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(launcher, 0)
      .map { InstalledApp(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
  }

  private fun protectedPackages(): Set<String> {
    val home = context.packageManager
      .resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)
      ?.activityInfo?.packageName
    return setOfNotNull(context.packageName, ShizukuShell.SHIZUKU_PACKAGE, SYSTEM_UI_PACKAGE, home)
  }

  private companion object {
    const val MAX_BRIGHTNESS_SETTING = 255
    const val STATE_CHECKS = 10
    const val STATE_CHECK_MS = 150L
    const val SYSTEM_UI_PACKAGE = "com.android.systemui"
  }
}
