package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object AppsTools {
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

  val exploreApp = ToolSpec(
    name = "explore_app",
    description = "Finds every way into an installed app: what it accepts from other apps (shared text, searches, its own " +
      "links, ready to use in make_action), data other apps can read from it, folders it keeps on the phone, and the " +
      "actions already saved for it. Use it when no saved action fits, then try one of the ways with your tools.",
    params = listOf(ToolParam("name", ParamType.TEXT, "The app's name, like Keep.")),
    risk = Risk.READ,
  )

  val all = listOf(openApp, open, exploreApp)
}
