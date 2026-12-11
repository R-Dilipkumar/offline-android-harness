package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.OutsideText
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

  val openKinds = listOf("website", "search", "settings", "directions")

  val open = ToolSpec(
    name = "open",
    description = "Opens a website, a web search, a page of Settings, or directions in the map app.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "What to open.", choices = openKinds),
      ToolParam(
        "target",
        ParamType.TEXT,
        "The web address, the search words, the place, or the settings page: ${settingsPages.joinToString(", ")}.",
      ),
      ToolParam("browser", ParamType.TEXT, "A browser for a search, only if the user named one.", required = false),
    ),
    risk = Risk.CHANGE,
    sendsOut = ToolSpec.whenActionIs("website", "search", "directions"),
  )

  val clockKinds = listOf("timer", "alarm")

  val clock = ToolSpec(
    name = "clock",
    description = "Starts a timer or sets an alarm in the clock app.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "timer or alarm.", choices = clockKinds),
      ToolParam("seconds", ParamType.WHOLE_NUMBER, "Timer length in seconds, like 300 for 5 minutes.", required = false),
      ToolParam("hour", ParamType.WHOLE_NUMBER, "Alarm hour, 0 to 23.", required = false),
      ToolParam("minute", ParamType.WHOLE_NUMBER, "Alarm minute, 0 to 59.", required = false),
      ToolParam("label", ParamType.TEXT, "A name, only if the user gave one.", required = false),
    ),
    risk = Risk.CHANGE,
    onByDefault = false,
  )

  val inspectApp = ToolSpec(
    name = "inspect_app",
    description = "Finds out what an installed app accepts from other apps (shared text, new events, searches, its own " +
      "links), with ready templates for make_action. Use it before making an action for an app.",
    params = listOf(ToolParam("name", ParamType.TEXT, "The app's name, like Keep.")),
    risk = Risk.READ,
    bringsOutsideText = OutsideText.KEPT,
  )

  val all = listOf(openApp, open, clock, inspectApp)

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
