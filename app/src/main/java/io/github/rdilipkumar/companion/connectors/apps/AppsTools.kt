package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object AppsTools {
  val settingsPages = listOf(
    "main", "wifi", "bluetooth", "mobile_network", "airplane_mode", "display", "sound", "battery",
    "apps", "location", "storage", "accessibility", "date_time", "language", "security", "developer_options", "nfc",
  )

  val findApp = ToolSpec(
    name = "find_app",
    description = "Finds installed apps by name, package or what they hold, hidden system apps included (like the one " +
      "that holds the contacts). Use it first when you don't know which app or data does what's asked.",
    params = listOf(ToolParam("words", ParamType.TEXT, "A name or what it does, like contacts, notes or Keep.")),
    risk = Risk.READ,
  )

  val lookInside = ToolSpec(
    name = "look_inside",
    description = "Shows what one app does for other apps: the actions it accepts and with what (use them with do), the " +
      "data it shares (read it with read_data), its folders, and the tools already saved for it.",
    params = listOf(ToolParam("app", ParamType.TEXT, "The app's name or package, like Phone or com.android.contacts.")),
    risk = Risk.READ,
  )

  val doIt = ToolSpec(
    name = "do",
    description = "Opens an app, a link or address, or a settings page, searches the web, or sends an app one of the " +
      "actions it accepts, with text or extras. Use it to get a job done and to try a way before saving it.",
    params = listOf(
      ToolParam(
        "target",
        ParamType.TEXT,
        "An app's name or package; a link or address like https://example.com, tel:123 or smsto:123; geo:0,0?q=a place " +
          "for a map or directions; or a settings page: settings:${settingsPages.joinToString("|")}.",
        required = false,
      ),
      ToolParam(
        "action",
        ParamType.TEXT,
        "What to do: view (the default), dial, send (share text), search, web_search, insert, edit, set_alarm, " +
          "set_timer, or a full action name from look_inside.",
        required = false,
      ),
      ToolParam("app", ParamType.TEXT, "The app that should do it, by name or package, when several could.", required = false),
      ToolParam("text", ParamType.TEXT, "Text to share, send or search for. With action=web_search, the words to look up.", required = false),
      ToolParam("type", ParamType.TEXT, "The kind of data, like text/plain.", required = false),
      ToolParam("extras", ParamType.TEXT_LIST, "More values the app takes, each key=value, like android.intent.extra.alarm.LENGTH=300.", required = false),
    ),
    risk = Risk.CHANGE,
    sendsOut = { arguments -> arguments["text"] != null || Doors.isWebLink(arguments["target"]?.toString().orEmpty()) },
    explain = { arguments -> Doors.describe(arguments) },
  )

  val all = listOf(findApp, lookInside, doIt)
}

/** The parts of `do` that don't need Android: names, extras and addresses as the model writes them. */
object Doors {
  const val VIEW = "android.intent.action.VIEW"
  const val SEND = "android.intent.action.SEND"
  const val SENDTO = "android.intent.action.SENDTO"
  const val DIAL = "android.intent.action.DIAL"
  const val CALL = "android.intent.action.CALL"
  const val SEARCH = "android.intent.action.SEARCH"
  const val WEB_SEARCH = "web_search"
  private const val ACTION_PREFIX = "android.intent.action."
  private const val EXTRA_TEXT = "android.intent.extra.TEXT"
  private const val EXTRA_SUBJECT = "android.intent.extra.SUBJECT"

  private val scheme = Regex("^([a-zA-Z][a-zA-Z0-9+.\\-]*):")
  private val blockedSchemes = setOf("file", "javascript", "data", "jar", "intent", "android-app")
  private val shortName = Regex("[a-z_ ]+")

  /** The full action name for what the model said, null for none; `call` becomes `dial`, which needs no permission. */
  fun actionName(said: String?): String? {
    val word = said?.trim()?.ifEmpty { null } ?: return null
    if ('.' in word) return word
    val lower = word.lowercase()
    if (!shortName.matches(lower)) throw ToolInputException("action must be a word like view or dial, or a full action name, got \"$said\"")
    return when (val name = lower.replace(' ', '_')) {
      "open", "view", "show" -> VIEW
      "share" -> SEND
      "call" -> DIAL
      WEB_SEARCH -> WEB_SEARCH
      else -> ACTION_PREFIX + name.uppercase()
    }
  }

  fun shortAction(action: String): String =
    if (action.startsWith(ACTION_PREFIX)) action.removePrefix(ACTION_PREFIX).lowercase() else action

  /** `key=value` pairs; whole numbers become numbers and true or false yes-or-no, as apps expect them. */
  fun extras(pairs: List<String>): Map<String, Any> = pairs.associate { pair ->
    val at = pair.indexOf('=')
    if (at <= 0) throw ToolInputException("each extra must be key=value, got \"$pair\"")
    val key = pair.substring(0, at).trim().let {
      when (it.lowercase()) {
        "text" -> EXTRA_TEXT
        "subject" -> EXTRA_SUBJECT
        else -> it
      }
    }
    val value = pair.substring(at + 1).trim()
    key to (value.toIntOrNull() ?: value.toBooleanStrictOrNull() ?: value)
  }

  fun schemeOf(target: String): String? = scheme.find(target.trim())?.groupValues?.get(1)?.lowercase()

  /** Whether [target] is an address (tel:, https:, content:) rather than an app's name or package. */
  fun isAddress(target: String): Boolean {
    val trimmed = target.trim()
    val head = schemeOf(trimmed) ?: return false
    // "com.android.contacts" has no colon; "Keep: notes" isn't a real scheme, but "geo:0,0?q=Chennai airport" is.
    return head != "settings" && head.length > 1 && trimmed.getOrNull(head.length + 1)?.isWhitespace() != true
  }

  fun isWebLink(target: String): Boolean = schemeOf(target) in setOf("http", "https")

  fun blocked(target: String): String? {
    val head = schemeOf(target) ?: return null
    return if (head in blockedSchemes) {
      if (head == "intent") "Give the parts as fields (action, target, app, extras) instead of an intent: address."
      else "$head: addresses can open private files or code, so do can't open them."
    } else {
      null
    }
  }

  /** The settings page asked for, also when written as action=settings target=wifi; null when it isn't one. */
  fun settingsPageFor(target: String?, action: String?): String? {
    val wanted = target?.trim().orEmpty()
    settingsPage(wanted)?.let { return it }
    if (action?.lowercase()?.contains("setting") != true || isAddress(wanted)) return null
    return settingsPage("settings:$wanted")
  }

  /** The settings page for `settings:wifi` or `settings`, null when [target] isn't one. */
  fun settingsPage(target: String): String? {
    val word = target.trim().lowercase()
    if (word != "settings" && !word.startsWith("settings:")) return null
    val page = word.removePrefix("settings").removePrefix(":").removeSuffix("settings").trim().replace("wi-fi", "wifi")
      .replace(' ', '_').ifEmpty { "main" }
    if (page !in AppsTools.settingsPages) throw ToolInputException("settings page must be one of ${AppsTools.settingsPages.joinToString()}, got \"$page\"")
    return page
  }

  /** Why [action] can't go to [target], for mix-ups a small model makes, or null. */
  fun mixUp(action: String, target: String?): String? {
    val scheme = target?.takeIf(::isAddress)?.let(::schemeOf)
    return when {
      action == SEND && scheme in setOf("tel", "sms", "smsto", "mailto") ->
        "send shares text with an app and takes no address. To text a number use action=sendto target=smsto:NUMBER text=the message."
      action == SENDTO && scheme == "tel" -> "To text a number use target=smsto:NUMBER, not tel:."
      action == DIAL && scheme != null && scheme != "tel" -> "dial takes target=tel:NUMBER."
      else -> null
    }
  }

  fun textExtra(action: String): String = if (action == SEARCH) "query" else EXTRA_TEXT

  fun describe(arguments: Map<String, Any?>): String {
    val target = arguments["target"]?.toString()?.trim().orEmpty()
    val action = arguments["action"]?.toString()?.trim()?.ifEmpty { null }
    val app = arguments["app"]?.toString()?.trim()?.ifEmpty { null }
    val text = arguments["text"]?.toString()?.trim()?.ifEmpty { null }
    return buildString {
      append(action ?: if (target.isNotEmpty() && !isAddress(target)) "open" else "view")
      if (target.isNotEmpty()) append(" $target")
      if (app != null) append(" in $app")
      if (text != null) append(" with \"$text\"")
      append('.')
    }
  }
}
