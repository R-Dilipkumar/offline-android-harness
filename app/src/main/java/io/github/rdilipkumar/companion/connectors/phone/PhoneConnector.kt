package io.github.rdilipkumar.companion.connectors.phone

import android.app.ActivityManager
import android.app.NotificationManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.nfc.NfcAdapter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import android.view.KeyEvent
import io.github.rdilipkumar.companion.agent.Approvals
import io.github.rdilipkumar.companion.agent.ChangeRecorder
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.connectors.apps.AppMatch
import io.github.rdilipkumar.companion.connectors.apps.AppNameMatcher
import io.github.rdilipkumar.companion.connectors.apps.InstalledApp
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

class PhoneConnector(
  private val context: Context,
  private val approvals: Approvals,
  private val changes: ChangeRecorder = ChangeRecorder.NONE,
) : Connector {
  override val id = "phone"
  override val title = "Phone settings"
  override val description =
    "Tells the time and how the phone is, switches Do Not Disturb, Wi-Fi, Bluetooth, battery saver, NFC and other " +
      "settings, reads what any setting is set to, sets the screen timeout, plays, pauses or skips music, and fully closes apps. The time, the phone's " +
      "status, volume, music and the flashlight work by themselves; the rest need Shizuku (see Shizuku below)."
  override val onByDefault = true

  override val tools = listOf(
    Tool(PhoneTools.phoneSetting) { change(it) },
    Tool(PhoneTools.media) { media(it) },
    Tool(PhoneTools.dateTime) { dateTime() },
    Tool(PhoneTools.status) { status() },
    Tool(PhoneTools.readSetting) { readSetting(it.text("words")) },
    Tool(PhoneTools.closeApp) { close(it) },
  )

  private suspend fun change(arguments: ToolArguments): String {
    val setting = arguments.text("setting").lowercase().replace(' ', '_').replace('-', '_')
    val words = PhoneTools.settingWords(setting)
    val value = PhoneTools.value(setting, arguments.text("value"))
    val before = stateOf(setting)
    val done = apply(setting, words, value)
    changes.change("phone_setting", words, before, stateOf(setting))
    return done
  }

  private suspend fun apply(setting: String, words: String, value: SettingValue): String {
    return when (value) {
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

  /** What [setting] is now, in words, for the log's before and after. */
  @Suppress("DEPRECATION")
  private fun stateOf(setting: String): String = try {
    val resolver = context.contentResolver
    when (setting) {
      "wifi" -> onOff(context.getSystemService(WifiManager::class.java).isWifiEnabled)
      "bluetooth" -> onOff(globalOn(Settings.Global.BLUETOOTH_ON))
      "airplane_mode" -> onOff(globalOn(Settings.Global.AIRPLANE_MODE_ON))
      "mobile_data" -> onOff(Settings.Global.getInt(resolver, "mobile_data", 0) != 0)
      "do_not_disturb" -> onOff(context.getSystemService(NotificationManager::class.java).currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL)
      "dark_mode" -> onOff(context.getSystemService(UiModeManager::class.java).nightMode == UiModeManager.MODE_NIGHT_YES)
      "auto_rotate" -> onOff(Settings.System.getInt(resolver, Settings.System.ACCELEROMETER_ROTATION, 0) != 0)
      "location" -> onOff(context.getSystemService(LocationManager::class.java).isLocationEnabled)
      "battery_saver" -> onOff(context.getSystemService(PowerManager::class.java).isPowerSaveMode)
      "nfc" -> NfcAdapter.getDefaultAdapter(context)?.let { onOff(it.isEnabled) } ?: "no NFC"
      "volume" -> {
        val audio = context.getSystemService(AudioManager::class.java)
        "${audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)}%"
      }
      "brightness" -> Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1).let { if (it < 0) "unknown" else "$it of $MAX_BRIGHTNESS_SETTING" }
      "screen_timeout" -> describeTime(Settings.System.getLong(resolver, Settings.System.SCREEN_OFF_TIMEOUT, 0))
      else -> "unknown"
    }
  } catch (e: RuntimeException) {
    "unknown (${e.javaClass.simpleName})"
  }

  private fun describeTime(ms: Long): String =
    if (ms % 60_000L == 0L) "${ms / 60_000L} minute${if (ms == 60_000L) "" else "s"}" else "${ms / 1000L} seconds"

  private suspend fun switch(setting: String, on: Boolean) {
    val cutsOff = (setting == "wifi" && !on) || (setting == "airplane_mode" && on)
    if (cutsOff && Settings.Global.getInt(context.contentResolver, ADB_WIFI_ENABLED, 0) == 1 &&
      !approvals.ask("Shizuku runs over wireless debugging, so this cuts it off and the companion can't switch it back. Go on?", always = true)
    ) {
      throw ToolFailure("The user kept it as it was, because it would cut off Shizuku.")
    }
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
          throw ToolFailure("This phone doesn't let apps switch NFC (exit code ${result.exitCode}). Open the NFC settings page with the open tool instead.")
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

  private fun dateTime(): String {
    val clock = if (DateFormat.is24HourFormat(context)) "H:mm" else "h:mm a"
    return ZonedDateTime.now().format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, $clock, zzzz", Locale.ENGLISH)) + "."
  }

  private fun status(): String {
    val resolver = context.contentResolver
    val battery = context.getSystemService(BatteryManager::class.java)
    val audio = context.getSystemService(AudioManager::class.java)
    val level = battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).takeIf { it in 0..100 }?.let { "$it%" } ?: "level unknown"
    val dnd = when (context.getSystemService(NotificationManager::class.java).currentInterruptionFilter) {
      NotificationManager.INTERRUPTION_FILTER_ALL -> "off"
      NotificationManager.INTERRUPTION_FILTER_UNKNOWN -> "unknown"
      else -> "on"
    }
    val ringer = when (audio.ringerMode) {
      AudioManager.RINGER_MODE_SILENT -> "silent"
      AudioManager.RINGER_MODE_VIBRATE -> "vibrate"
      else -> "ring"
    }
    val volume = audio.getStreamVolume(AudioManager.STREAM_MUSIC) * 100 / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    val rawBrightness = Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS, -1)
    val brightness = when {
      Settings.System.getInt(resolver, Settings.System.SCREEN_BRIGHTNESS_MODE, 0) == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC -> "auto"
      rawBrightness in 0..MAX_BRIGHTNESS_SETTING -> "${rawBrightness * 100 / MAX_BRIGHTNESS_SETTING}%"
      else -> "unknown"
    }
    val dark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
    val freeGb = StatFs(Environment.getDataDirectory().path).availableBytes / BYTES_PER_GB
    val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
    val name = Settings.Global.getString(resolver, Settings.Global.DEVICE_NAME) ?: "${Build.MANUFACTURER} ${Build.MODEL}"
    return "Battery $level, ${if (battery.isCharging) "charging" else "not charging"}. Internet: ${connection()}. " +
      "Wi-Fi ${onOff(context.getSystemService(WifiManager::class.java).isWifiEnabled)}, " +
      "Bluetooth ${onOff(globalOn(Settings.Global.BLUETOOTH_ON))}, airplane mode ${onOff(globalOn(Settings.Global.AIRPLANE_MODE_ON))}, " +
      "location ${onOff(context.getSystemService(LocationManager::class.java).isLocationEnabled)}. " +
      "Do Not Disturb $dnd, ringer $ringer, media volume $volume%, brightness $brightness, dark mode ${onOff(dark)}. " +
      "Free storage ${String.format(Locale.ROOT, "%.1f", freeGb)} GB. Free memory (RAM) " +
      "${String.format(Locale.ROOT, "%.1f", memory.availMem / BYTES_PER_GB)} of ${String.format(Locale.ROOT, "%.1f", memory.totalMem / BYTES_PER_GB)} GB. $name, Android ${Build.VERSION.RELEASE}, " +
      "on for ${describeUptime(SystemClock.elapsedRealtime())} since it restarted."
  }

  private suspend fun readSetting(said: String): String {
    val words = PhoneTools.settingWordsFrom(said)
    if (words.isEmpty()) throw ToolInputException("words must be part of a setting's name, like font scale, got \"$said\"")
    val lines = SETTING_NAMESPACES.flatMap { namespace ->
      shell("settings", "list", namespace).lines().filter { '=' in it }.map { "$namespace $it" }
    }
    val found = PhoneTools.findSettings(words, lines, MAX_SETTINGS_FOUND)
    if (found.isEmpty()) return "No setting's name contains ${words.joinToString(" or ")}. Try Android's own word for it."
    val allWords = found.first().substringAfter(' ').substringBefore('=').lowercase().let { name -> words.all { it in name } }
    return (if (allWords) "" else "No setting's name has all of those words. Closest:\n") +
      found.joinToString("\n") { it.take(MAX_SETTING_LINE) }
  }

  private fun connection(): String {
    val connectivity = context.getSystemService(ConnectivityManager::class.java)
    val network = connectivity.getNetworkCapabilities(connectivity.activeNetwork)
    return when {
      network == null -> "none"
      network.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
      network.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile data"
      network.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "a cable"
      else -> "some other connection"
    }
  }

  private fun globalOn(key: String): Boolean = Settings.Global.getInt(context.contentResolver, key, 0) != 0

  private fun onOff(on: Boolean): String = if (on) "on" else "off"

  private fun describeUptime(ms: Long): String {
    val minutes = ms / 60_000L
    val hours = minutes / 60
    val days = hours / 24
    return when {
      days > 0 -> "$days days and ${hours % 24} hours"
      hours > 0 -> "$hours hours and ${minutes % 60} minutes"
      else -> "$minutes minutes"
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
      is AppMatch.Several -> throw ToolFailure("Several apps match \"$spoken\": ${match.apps.joinToString { "${it.label} (${it.packageName})" }}. Ask the user which one, or give its package name.")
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
  private suspend fun installedApps(): List<InstalledApp> = withContext(Dispatchers.Default) {
    val packageManager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    packageManager.queryIntentActivities(launcher, 0)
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
    const val BYTES_PER_GB = 1_000_000_000.0
    const val MAX_SETTINGS_FOUND = 8
    const val MAX_SETTING_LINE = 120
    val SETTING_NAMESPACES = listOf("system", "secure", "global")
    const val STATE_CHECKS = 10
    const val STATE_CHECK_MS = 150L
    const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    const val ADB_WIFI_ENABLED = "adb_wifi_enabled"
  }
}
