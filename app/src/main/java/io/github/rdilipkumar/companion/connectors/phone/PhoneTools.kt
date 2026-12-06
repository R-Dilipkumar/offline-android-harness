package io.github.rdilipkumar.companion.connectors.phone

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

sealed interface SettingValue {
  data class Switch(val on: Boolean) : SettingValue
  data class Percent(val percent: Int) : SettingValue
  data class Step(val up: Boolean) : SettingValue
}

object PhoneTools {
  const val STEP_PERCENT = 20

  val switches = listOf(
    "do_not_disturb", "wifi", "bluetooth", "airplane_mode", "mobile_data", "flashlight", "dark_mode", "auto_rotate", "location",
  )
  val levels = listOf("brightness", "volume")

  val phoneSetting = ToolSpec(
    name = "phone_setting",
    description = "Changes a setting on this phone right away, without opening Settings.",
    params = listOf(
      ToolParam("setting", ParamType.TEXT, "Which setting to change.", choices = switches + levels),
      ToolParam("value", ParamType.TEXT, "on or off. For brightness and volume: a percent from 0 to 100, or up or down."),
    ),
    risk = Risk.CHANGE,
  )

  val closeApp = ToolSpec(
    name = "close_app",
    description = "Fully closes (force stops) an app that is running on this phone.",
    params = listOf(ToolParam("name", ParamType.TEXT, "The app's name as the user said it, for example Instagram.")),
    risk = Risk.CHANGE,
  )

  val all = listOf(phoneSetting, closeApp)

  fun value(setting: String, said: String): SettingValue {
    val word = said.trim().lowercase().removeSuffix("%").trim()
    if (setting in switches) {
      return when (word) {
        "on", "true", "yes", "enable", "enabled", "start" -> SettingValue.Switch(true)
        "off", "false", "no", "disable", "disabled", "stop" -> SettingValue.Switch(false)
        else -> throw ToolInputException("value for $setting must be on or off, got \"$said\"")
      }
    }
    if (setting !in levels) throw ToolInputException("setting must be one of ${(switches + levels).joinToString()}, got \"$setting\"")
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

  fun settingWords(setting: String): String = when (setting) {
    "do_not_disturb" -> "Do Not Disturb"
    "wifi" -> "Wi-Fi"
    "bluetooth" -> "Bluetooth"
    "airplane_mode" -> "airplane mode"
    "mobile_data" -> "mobile data"
    "dark_mode" -> "dark mode"
    "auto_rotate" -> "auto-rotate"
    else -> setting.replace('_', ' ')
  }
}
