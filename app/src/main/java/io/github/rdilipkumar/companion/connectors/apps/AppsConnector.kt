package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.connectors.phone.ShizukuState
import io.github.rdilipkumar.companion.connectors.phone.ShizukuShell
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.net.URLEncoder

private const val MAX_LINK_KINDS = 8

class AppsConnector(private val context: Context, private val opener: ScreenOpener) : Connector {
  override val id = "apps"
  override val title = "Apps, links and clock"
  override val description =
    "Opens apps, links, settings pages and web searches, sets timers and alarms, and copies text. Needs no special " +
      "permission. A web search sends what you search for to Google through your browser."
  override val onByDefault = true

  override val tools = listOf(
    Tool(AppsTools.openApp) { openApp(it) },
    Tool(AppsTools.open) { open(it) },
    Tool(AppsTools.clock) { clock(it) },
    Tool(AppsTools.inspectApp) { inspect(it) },
  )

  private suspend fun inspect(arguments: ToolArguments): String {
    val app = findApp(arguments.text("name"))
    val pkg = app.packageName
    val pm = context.packageManager
    fun takes(intent: Intent): Boolean = pm.queryIntentActivities(intent.setPackage(pkg), 0).isNotEmpty()
    val found = buildList {
      if (takes(Intent(Intent.ACTION_SEND).setType("text/plain"))) {
        add("shared text: intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=$pkg;end")
      }
      if (takes(Intent(Intent.ACTION_INSERT, Uri.parse("content://com.android.calendar/events")))) {
        add("a new calendar event: intent://com.android.calendar/events#Intent;scheme=content;action=android.intent.action.INSERT;S.title={title};package=$pkg;end")
      }
      if (takes(Intent(Intent.ACTION_SEARCH))) add("a search: intent:#Intent;action=android.intent.action.SEARCH;S.query={query};package=$pkg;end")
      if (takes(Intent(Intent.ACTION_WEB_SEARCH))) add("a web search: intent:#Intent;action=android.intent.action.WEB_SEARCH;S.query={query};package=$pkg;end")
      if (takes(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")))) add("a new email: link mailto:{to}?subject={subject}")
      if (takes(Intent(Intent.ACTION_DIAL, Uri.parse("tel:1")))) add("a phone number: link tel:{number}")
      if (takes(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:1")))) add("a text message: link smsto:{number}")
    }
    val links = ownLinks(pkg)
    return buildString {
      append("${app.label} ($pkg)")
      if (found.isEmpty() && links == null) append(" doesn't take shared text, events or searches from other apps. It can still be opened, or worked with screen control.")
      if (found.isNotEmpty()) append(" accepts:\n").append(found.joinToString("\n") { "- $it" })
      links?.let { append("\n").append(it) }
    }
  }

  /** The link schemes and web hosts the app opens, read from Android's package records (needs Shizuku). */
  private suspend fun ownLinks(pkg: String): String? {
    if (ShizukuShell.state(context) != ShizukuState.READY) return null
    val dump = try {
      ShizukuShell.run(context, "dumpsys", "package", pkg).output
    } catch (e: ToolFailure) {
      return null
    }
    val schemes = Regex("Scheme: \"([^\"]+)\"").findAll(dump).map { it.groupValues[1] }.filter { it !in setOf("http", "https", "file", "content") }.distinct().take(MAX_LINK_KINDS).toList()
    val hosts = Regex("Authority: \"([^\"]+)\"").findAll(dump).map { it.groupValues[1] }.filter { '.' in it && !it.endsWith(".provider") }.distinct().take(MAX_LINK_KINDS).toList()
    if (schemes.isEmpty() && hosts.isEmpty()) return null
    return buildString {
      append("Its own links")
      if (schemes.isNotEmpty()) append(", starting with: ").append(schemes.joinToString { "$it:" })
      if (hosts.isNotEmpty()) append(", web addresses on: ").append(hosts.joinToString())
      append(". A link action can open them, like https://${hosts.firstOrNull() ?: "example.com"}/...")
    }
  }

  private suspend fun open(arguments: ToolArguments): String = when (arguments.action(AppsTools.openKinds)) {
    "website" -> openLink(arguments.renamed("target" to "url"))
    "search" -> webSearch(arguments.renamed("target" to "query", "browser" to "app"))
    "settings" -> openSettings(arguments.renamed("target" to "page"))
    else -> directions(arguments.renamed("target" to "place"))
  }

  private suspend fun clock(arguments: ToolArguments): String =
    if (arguments.action(AppsTools.clockKinds) == "timer") setTimer(arguments) else setAlarm(arguments)

  private val settingsActions = mapOf(
    "main" to Settings.ACTION_SETTINGS,
    "wifi" to Settings.ACTION_WIFI_SETTINGS,
    "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS,
    "mobile_network" to Settings.ACTION_DATA_ROAMING_SETTINGS,
    "airplane_mode" to Settings.ACTION_AIRPLANE_MODE_SETTINGS,
    "display" to Settings.ACTION_DISPLAY_SETTINGS,
    "sound" to Settings.ACTION_SOUND_SETTINGS,
    "battery" to Intent.ACTION_POWER_USAGE_SUMMARY,
    "apps" to Settings.ACTION_APPLICATION_SETTINGS,
    "location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS,
    "storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS,
    "accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
    "date_time" to Settings.ACTION_DATE_SETTINGS,
    "language" to Settings.ACTION_LOCALE_SETTINGS,
    "security" to Settings.ACTION_SECURITY_SETTINGS,
    "developer_options" to Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,
    "nfc" to Settings.ACTION_NFC_SETTINGS,
  )

  init {
    check(settingsActions.keys == AppsTools.settingsPages.toSet()) { "Settings pages and their actions don't match" }
  }

  private suspend fun openApp(arguments: ToolArguments): String {
    val app = findApp(arguments.text("name"))
    val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
      ?: throw ToolFailure("${app.label} can't be opened from another app.")
    opener.start(launch, "${app.label} could not be opened.", expectScreen = true)
    return "Opened ${app.label}."
  }

  private suspend fun setTimer(arguments: ToolArguments): String {
    val seconds = arguments.wholeNumber("seconds")
    if (seconds !in 1..AppsTools.MAX_TIMER_SECONDS) {
      throw ToolInputException("seconds must be from 1 to ${AppsTools.MAX_TIMER_SECONDS}, got $seconds")
    }
    val label = arguments.textOrNull("label")
    val intent = Intent(AlarmClock.ACTION_SET_TIMER)
      .putExtra(AlarmClock.EXTRA_LENGTH, seconds.toInt())
      .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
    opener.start(intent, "No clock app on this phone can set timers.", expectScreen = false)
    return "Started a timer for ${AppsTools.durationWords(seconds)}" + (label?.let { " called $it" } ?: "") + "."
  }

  private suspend fun setAlarm(arguments: ToolArguments): String {
    val hour = arguments.wholeNumber("hour")
    val minute = arguments.wholeNumberOrNull("minute") ?: 0L
    if (hour !in 0..23) throw ToolInputException("hour must be from 0 to 23, got $hour")
    if (minute !in 0..59) throw ToolInputException("minute must be from 0 to 59, got $minute")
    val label = arguments.textOrNull("label")
    val intent = Intent(AlarmClock.ACTION_SET_ALARM)
      .putExtra(AlarmClock.EXTRA_HOUR, hour.toInt())
      .putExtra(AlarmClock.EXTRA_MINUTES, minute.toInt())
      .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
    opener.start(intent, "No clock app on this phone can set alarms.", expectScreen = false)
    return "Set an alarm for %02d:%02d".format(hour, minute) + (label?.let { " called $it" } ?: "") + "."
  }

  private suspend fun webSearch(arguments: ToolArguments): String {
    val query = arguments.text("query")
    val browser = arguments.textOrNull("app")?.let(::findApp)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SEARCH_URL + URLEncoder.encode(query, "UTF-8")))
    browser?.let { intent.setPackage(it.packageName) }
    opener.start(intent, browser?.let { "${it.label} can't open web pages." } ?: "No browser on this phone can open web pages.", expectScreen = true)
    return "Searched the web for \"$query\"" + (browser?.let { " in ${it.label}" } ?: "") + "."
  }

  private suspend fun openSettings(arguments: ToolArguments): String {
    val page = arguments.text("page").lowercase().removeSuffix("settings").trim().replace(' ', '_').ifEmpty { "main" }
    val action = settingsActions[page]
      ?: throw ToolInputException("page must be one of ${AppsTools.settingsPages.joinToString()}, got \"$page\"")
    val words = page.replace('_', ' ')
    opener.start(Intent(action), "This phone has no $words settings page.", expectScreen = true)
    return "Opened the $words settings."
  }

  private suspend fun openLink(arguments: ToolArguments): String {
    val link = Links.webLink(arguments.text("url"))
    opener.start(Intent(Intent.ACTION_VIEW, Uri.parse(link)), "No app on this phone can open $link.", expectScreen = true)
    return "Opened $link."
  }

  private suspend fun directions(arguments: ToolArguments): String {
    val place = arguments.text("place")
    opener.start(Intent(Intent.ACTION_VIEW, Uri.parse(Links.directions(place))), "No map app or browser can show directions.", expectScreen = true)
    return "Opened directions to $place."
  }

  private fun findApp(spokenName: String): InstalledApp {
    val apps = installedApps()
    apps.firstOrNull { it.packageName == spokenName.trim() }?.let { return it }
    return matchApp(spokenName, apps)
  }

  private fun matchApp(spokenName: String, apps: List<InstalledApp>): InstalledApp = when (val match = AppNameMatcher.match(spokenName, apps)) {
    is AppMatch.Found -> match.app
    is AppMatch.Several ->
      throw ToolFailure("Several apps match \"$spokenName\": ${match.apps.joinToString { "${it.label} (${it.packageName})" }}. Ask the user which one, or give its package name.")
    AppMatch.None -> throw ToolFailure("No app called \"$spokenName\" is installed.")
  }

  @Suppress("DEPRECATION")
  private fun installedApps(): List<InstalledApp> {
    val packageManager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(launcher, 0)
      .map { InstalledApp(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
  }

  private companion object {
    const val SEARCH_URL = "https://www.google.com/search?q="
  }
}
