package io.github.rdilipkumar.companion.connectors.apps

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.Settings
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.net.URLEncoder

class AppsConnector(
  private val context: Context,
  private val canOpenFromBackground: () -> Boolean = { false },
) : Connector {
  override val id = "apps"
  override val title = "Apps and clock"
  override val description =
    "Opens apps, settings pages and web searches, and sets timers and alarms. Needs no special permission. A web search sends what you search for to Google through your browser."
  override val onByDefault = true

  override val tools = listOf(
    Tool(AppsTools.openApp) { openApp(it) },
    Tool(AppsTools.setTimer) { setTimer(it) },
    Tool(AppsTools.setAlarm) { setAlarm(it) },
    Tool(AppsTools.webSearch) { webSearch(it) },
    Tool(AppsTools.openSettings) { openSettings(it) },
  )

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
  )

  init {
    check(settingsActions.keys == AppsTools.settingsPages.toSet()) { "Settings pages and their actions don't match" }
  }

  private fun openApp(arguments: ToolArguments): String {
    val app = findApp(arguments.text("name"))
    val launch = context.packageManager.getLaunchIntentForPackage(app.packageName)
      ?: throw ToolFailure("${app.label} can't be opened from another app.")
    start(launch, "${app.label} could not be opened.")
    return "Opened ${app.label}."
  }

  private fun setTimer(arguments: ToolArguments): String {
    val seconds = arguments.wholeNumber("seconds")
    if (seconds !in 1..AppsTools.MAX_TIMER_SECONDS) {
      throw ToolInputException("seconds must be from 1 to ${AppsTools.MAX_TIMER_SECONDS}, got $seconds")
    }
    val label = arguments.textOrNull("label")
    val intent = Intent(AlarmClock.ACTION_SET_TIMER)
      .putExtra(AlarmClock.EXTRA_LENGTH, seconds.toInt())
      .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
    start(intent, "No clock app on this phone can set timers.")
    return "Started a timer for ${AppsTools.durationWords(seconds)}" + (label?.let { " called $it" } ?: "") + "."
  }

  private fun setAlarm(arguments: ToolArguments): String {
    val hour = arguments.wholeNumber("hour")
    val minute = arguments.wholeNumber("minute")
    if (hour !in 0..23) throw ToolInputException("hour must be from 0 to 23, got $hour")
    if (minute !in 0..59) throw ToolInputException("minute must be from 0 to 59, got $minute")
    val label = arguments.textOrNull("label")
    val intent = Intent(AlarmClock.ACTION_SET_ALARM)
      .putExtra(AlarmClock.EXTRA_HOUR, hour.toInt())
      .putExtra(AlarmClock.EXTRA_MINUTES, minute.toInt())
      .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
    label?.let { intent.putExtra(AlarmClock.EXTRA_MESSAGE, it) }
    start(intent, "No clock app on this phone can set alarms.")
    return "Set an alarm for %02d:%02d".format(hour, minute) + (label?.let { " called $it" } ?: "") + "."
  }

  private fun webSearch(arguments: ToolArguments): String {
    val query = arguments.text("query")
    val browser = arguments.textOrNull("app")?.let(::findApp)
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(SEARCH_URL + URLEncoder.encode(query, "UTF-8")))
    browser?.let { intent.setPackage(it.packageName) }
    start(intent, browser?.let { "${it.label} can't open web pages." } ?: "No browser on this phone can open web pages.")
    return "Searched the web for \"$query\"" + (browser?.let { " in ${it.label}" } ?: "") + "."
  }

  private fun openSettings(arguments: ToolArguments): String {
    val page = arguments.text("page")
    val action = settingsActions[page]
      ?: throw ToolInputException("page must be one of ${AppsTools.settingsPages.joinToString()}, got \"$page\"")
    val words = page.replace('_', ' ')
    start(Intent(action), "This phone has no $words settings page.")
    return "Opened the $words settings."
  }

  private fun findApp(spokenName: String): InstalledApp = when (val match = AppNameMatcher.match(spokenName, installedApps())) {
    is AppMatch.Found -> match.app
    is AppMatch.Several ->
      throw ToolFailure("Several apps match \"$spokenName\": ${match.apps.joinToString { it.label }}. Ask the user which one.")
    AppMatch.None -> throw ToolFailure("No app called \"$spokenName\" is installed.")
  }

  @Suppress("DEPRECATION")
  private fun installedApps(): List<InstalledApp> {
    val packageManager = context.packageManager
    val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return packageManager.queryIntentActivities(launcher, 0)
      .map { InstalledApp(it.loadLabel(packageManager).toString(), it.activityInfo.packageName) }
  }

  private fun start(intent: Intent, failure: String) {
    if (!canOpenScreens()) {
      throw ToolFailure(
        "Android doesn't let this app open a screen while it's in the background, so it didn't happen. " +
          "The user can come back to the app and ask again, or turn on Screen control in Settings.",
      )
    }
    try {
      context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
      throw ToolFailure(failure, e)
    } catch (e: SecurityException) {
      throw ToolFailure(failure, e)
    }
  }

  private fun canOpenScreens(): Boolean {
    if (canOpenFromBackground()) return true
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
  }

  private companion object {
    const val SEARCH_URL = "https://www.google.com/search?q="
  }
}
