package io.github.rdilipkumar.companion.connectors.phone

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

sealed interface LevelValue {
  data class Percent(val percent: Int) : LevelValue
  data class Step(val up: Boolean) : LevelValue
}

/** The few phone abilities that need Android's own APIs; every other setting is a shell action the user adds. */
object PhoneTools {
  const val STEP_PERCENT = 20

  val deviceActions = listOf("volume", "flashlight", "media")
  val mediaActions = listOf("play", "pause", "next", "previous")

  val device = ToolSpec(
    name = "device",
    description = "Sets the media volume, switches the flashlight, or plays, pauses or skips the music in any app. " +
      "Needs no setup.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "What to change.", choices = deviceActions),
      ToolParam(
        "value",
        ParamType.TEXT,
        "volume: a percent from 0 to 100, or up or down. flashlight: on or off. media: play, pause, next or previous.",
      ),
    ),
    risk = Risk.CHANGE,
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

  val all = listOf(device, dateTime, status)

  fun level(said: String): LevelValue {
    val word = said.trim().lowercase().removeSuffix("%").trim()
    return when (word) {
      "up", "higher", "louder", "increase" -> LevelValue.Step(up = true)
      "down", "lower", "quieter", "decrease" -> LevelValue.Step(up = false)
      "max", "full" -> LevelValue.Percent(100)
      "off", "min", "mute" -> LevelValue.Percent(0)
      else -> {
        val percent = word.toDoubleOrNull()?.toInt()
          ?: throw ToolInputException("value for volume must be a percent from 0 to 100, up or down, got \"$said\"")
        if (percent !in 0..100) throw ToolInputException("value for volume must be from 0 to 100, got $percent")
        LevelValue.Percent(percent)
      }
    }
  }

  fun onOff(said: String): Boolean = when (said.trim().lowercase()) {
    "on", "true", "yes", "enable", "enabled", "start" -> true
    "off", "false", "no", "disable", "disabled", "stop" -> false
    else -> throw ToolInputException("value for flashlight must be on or off, got \"$said\"")
  }

  fun mediaAction(said: String): String = when (val word = said.trim().lowercase().replace(' ', '_')) {
    "play", "resume", "start" -> "play"
    "pause", "stop" -> "pause"
    "next", "skip", "next_track" -> "next"
    "previous", "prev", "back", "previous_track" -> "previous"
    "play_pause", "toggle" -> "toggle"
    else -> throw ToolInputException("value for media must be one of ${mediaActions.joinToString()}, got \"$word\"")
  }
}
