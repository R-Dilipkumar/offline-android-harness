package io.github.rdilipkumar.companion.connectors.phone

import io.github.rdilipkumar.companion.agent.tools.Need
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

sealed interface SettingValue {
  data class Switch(val on: Boolean) : SettingValue
  data class Percent(val percent: Int) : SettingValue
  data class Step(val up: Boolean) : SettingValue
  data class Duration(val ms: Long) : SettingValue
}

object PhoneTools {
  const val STEP_PERCENT = 20

  val switches = listOf(
    "do_not_disturb", "wifi", "bluetooth", "airplane_mode", "mobile_data", "flashlight", "dark_mode", "auto_rotate", "location",
    "battery_saver", "nfc",
  )
  val levels = listOf("brightness", "volume")
  val times = listOf("screen_timeout")
  val mediaActions = listOf("play", "pause", "next", "previous")

  private const val MIN_TIMEOUT_MS = 10_000L
  private const val MAX_TIMEOUT_MS = 1_800_000L
  private val duration = Regex("(\\d+(?:\\.\\d+)?)\\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|h)?")

  val phoneSetting = ToolSpec(
    name = "phone_setting",
    description = "Changes a setting on this phone right away, without opening Settings.",
    params = listOf(
      ToolParam("setting", ParamType.TEXT, "Which setting to change.", choices = switches + levels + times),
      ToolParam(
        "value",
        ParamType.TEXT,
        "on or off. For brightness and volume: a percent from 0 to 100, or up or down. For screen_timeout: a time like 30 seconds or 2 minutes.",
      ),
    ),
    risk = Risk.CHANGE,
    onByDefault = false,
    needs = setOf(Need.SHIZUKU),
  )

  val closeApp = ToolSpec(
    name = "close_app",
    description = "Fully closes (force stops) an app that is running on this phone.",
    params = listOf(ToolParam("name", ParamType.TEXT, "The app's name as the user said it, for example Instagram.")),
    risk = Risk.CHANGE,
    onByDefault = false,
    needs = setOf(Need.SHIZUKU),
  )

  val media = ToolSpec(
    name = "media_control",
    description = "Plays, pauses or skips the music or video playing in any app.",
    params = listOf(ToolParam("action", ParamType.TEXT, "What to do.", choices = mediaActions)),
    risk = Risk.CHANGE,
    onByDefault = false,
  )

  val dateTime = ToolSpec(
    name = "date_time",
    description = "Tells the current date, time, day of the week and time zone on this phone.",
    params = emptyList(),
    risk = Risk.READ,
  )

  val status = ToolSpec(
    name = "phone_status",
    description = "Reads how the phone is now: battery, charging, internet, Wi-Fi, Bluetooth, Do Not Disturb, volume, " +
      "brightness, storage, memory, Android version and uptime.",
    params = emptyList(),
    risk = Risk.READ,
  )

  val readSetting = ToolSpec(
    name = "read_setting",
    description = "Tells what any Android setting is set to, even developer options, by the words in its name.",
    params = listOf(ToolParam("words", ParamType.TEXT, "Words from the setting's name, like font scale.")),
    risk = Risk.READ,
    needs = setOf(Need.SHIZUKU),
  )

  val all = listOf(phoneSetting, media, dateTime, status, readSetting, closeApp)

  private class Found(val line: String, val hits: Int, val rarity: Double, val length: Int)

  /**
   * Settings whose names contain [words], best first: most words matched, then rarer words (font beats size), then
   * shorter names. Each line is "namespace name=value".
   */
  fun findSettings(words: List<String>, lines: List<String>, max: Int): List<String> {
    val names = lines.map { it.substringAfter(' ').substringBefore('=').lowercase() }
    val keysWith = words.associateWith { word -> names.count { word in it } }
    return lines.indices
      .mapNotNull { i ->
        val matched = words.filter { it in names[i] }
        if (matched.isEmpty()) null else Found(lines[i], matched.size, matched.sumOf { 1.0 / keysWith.getValue(it) }, names[i].length)
      }
      .sortedWith(compareByDescending<Found> { it.hits }.thenByDescending { it.rarity }.thenBy { it.length })
      .take(max)
      .map { it.line }
  }

  fun settingWordsFrom(said: String): List<String> =
    said.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 1 && it != "the" && it != "setting" && it != "settings" }

  fun value(setting: String, said: String): SettingValue {
    val word = said.trim().lowercase().removeSuffix("%").trim()
    if (setting in switches) {
      return when (word) {
        "on", "true", "yes", "enable", "enabled", "start" -> SettingValue.Switch(true)
        "off", "false", "no", "disable", "disabled", "stop" -> SettingValue.Switch(false)
        else -> throw ToolInputException("value for $setting must be on or off, got \"$said\"")
      }
    }
    if (setting in times) return SettingValue.Duration(durationMs(setting, word))
    if (setting !in levels) throw ToolInputException("setting must be one of ${(switches + levels + times).joinToString()}, got \"$setting\"")
    return when (word) {
      "up", "higher", "louder", "brighter", "increase" -> SettingValue.Step(up = true)
      "down", "lower", "quieter", "dimmer", "decrease" -> SettingValue.Step(up = false)
      "max", "full" -> SettingValue.Percent(100)
      "off", "min", "mute" -> SettingValue.Percent(0)
      else -> {
        val percent = word.toDoubleOrNull()?.toInt()
          ?: throw ToolInputException("value for $setting must be a percent from 0 to 100, up or down, got \"$said\"")
        if (percent !in 0..100) throw ToolInputException("value for $setting must be from 0 to 100, got $percent")
        SettingValue.Percent(percent)
      }
    }
  }

  private fun durationMs(setting: String, said: String): Long {
    val match = duration.matchEntire(said)
      ?: throw ToolInputException("value for $setting must be a time like 30 seconds or 2 minutes, got \"$said\"")
    val unitMs = when (match.groupValues[2].firstOrNull()) {
      'm' -> 60_000L
      'h' -> 3_600_000L
      else -> 1_000L
    }
    val ms = (match.groupValues[1].toDouble() * unitMs).toLong()
    if (ms !in MIN_TIMEOUT_MS..MAX_TIMEOUT_MS) throw ToolInputException("value for $setting must be from 10 seconds to 30 minutes, got \"$said\"")
    return ms
  }

  fun settingWords(setting: String): String = when (setting) {
    "do_not_disturb" -> "Do Not Disturb"
    "wifi" -> "Wi-Fi"
    "bluetooth" -> "Bluetooth"
    "airplane_mode" -> "airplane mode"
    "mobile_data" -> "mobile data"
    "dark_mode" -> "dark mode"
    "auto_rotate" -> "auto-rotate"
    "battery_saver" -> "battery saver"
    "nfc" -> "NFC"
    "screen_timeout" -> "the screen timeout"
    else -> setting.replace('_', ' ')
  }
}
