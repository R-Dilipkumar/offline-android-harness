package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object AppsTools {
  const val MAX_TIMER_SECONDS = 86_400L

  val settingsPages = listOf(
    "main", "wifi", "bluetooth", "mobile_network", "airplane_mode", "display", "sound", "battery",
    "apps", "location", "storage", "accessibility", "date_time", "language", "security", "developer_options", "nfc",
  )

  val openApp = ToolSpec(
    name = "open_app",
    description = "Opens any app installed on this phone by its name.",
    params = listOf(ToolParam("name", ParamType.TEXT, "The app's name as the user said it, for example Chrome.")),
    risk = Risk.CHANGE,
  )

  val setTimer = ToolSpec(
    name = "set_timer",
    description = "Starts a countdown timer in the clock app.",
    params = listOf(
      ToolParam("seconds", ParamType.WHOLE_NUMBER, "Length of the timer in seconds, for example 300 for 5 minutes."),
      ToolParam("label", ParamType.TEXT, "A short name for the timer, only if the user gave one.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  val setAlarm = ToolSpec(
    name = "set_alarm",
    description = "Sets an alarm in the clock app.",
    params = listOf(
      ToolParam("hour", ParamType.WHOLE_NUMBER, "Hour on a 24-hour clock, from 0 to 23."),
      ToolParam("minute", ParamType.WHOLE_NUMBER, "Minute, from 0 to 59."),
      ToolParam("label", ParamType.TEXT, "A short name for the alarm, only if the user gave one.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  val webSearch = ToolSpec(
    name = "web_search",
    description = "Searches the web in a browser on this phone. It opens the browser by itself, so don't open the browser first.",
    params = listOf(
      ToolParam("query", ParamType.TEXT, "What to search for."),
      ToolParam("app", ParamType.TEXT, "The browser to use, only if the user named one, for example Chrome.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  val openSettings = ToolSpec(
    name = "open_settings",
    description = "Opens a page of this phone's Settings app on the screen, for when the user wants to see or change something there.",
    params = listOf(ToolParam("page", ParamType.TEXT, "Which settings page to open. main is the first page of Settings.", choices = settingsPages)),
    risk = Risk.CHANGE,
  )

  val openLink = ToolSpec(
    name = "open_link",
    description = "Opens a web page in the browser.",
    params = listOf(ToolParam("url", ParamType.TEXT, "The full address, like https://example.com.")),
    risk = Risk.CHANGE,
  )

  val copyText = ToolSpec(
    name = "copy_text",
    description = "Copies text to the phone's clipboard, so the user can paste it anywhere.",
    params = listOf(ToolParam("text", ParamType.TEXT, "The text to copy.")),
    risk = Risk.CHANGE,
  )

  val all = listOf(openApp, setTimer, setAlarm, webSearch, openSettings, openLink, copyText)

  fun durationWords(seconds: Long): String {
    val hours = seconds / 3600
    val minutes = seconds % 3600 / 60
    val rest = seconds % 60
    return listOfNotNull(
      plural(hours, "hour").takeIf { hours > 0 },
      plural(minutes, "minute").takeIf { minutes > 0 },
      plural(rest, "second").takeIf { rest > 0 },
    ).joinToString(" ")
  }

  private fun plural(count: Long, unit: String): String = if (count == 1L) "1 $unit" else "$count ${unit}s"
}
