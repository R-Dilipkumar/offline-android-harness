package io.github.rdilipkumar.companion.connectors.custom

import io.github.rdilipkumar.companion.agent.tools.Need
import io.github.rdilipkumar.companion.agent.tools.OutsideText
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec
import io.github.rdilipkumar.companion.connectors.apps.Links
import io.github.rdilipkumar.companion.connectors.shell.ShellPolicy
import kotlinx.serialization.SerialName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
enum class CustomAction {
  @SerialName("shell") SHELL,
  @SerialName("link") LINK,
  /** An Android intent, written as an intent: URI, to reach another app (share to Keep, add a calendar event). */
  @SerialName("intent") INTENT,
  /** A bash command run in the Termux app, for scripts, python or curl without Shizuku. */
  @SerialName("termux") TERMUX,
  /** Steps in order: each runs a built-in tool or another action, and can use the results of the ones before it. */
  @SerialName("workflow") WORKFLOW,
}

@Serializable
data class CustomParam(val name: String, val description: String)

/** An action the user (or the model) made: one shell command, link, intent or Termux command, with {name} where each value goes; or a workflow of [steps]. */
@Serializable
data class CustomTool(
  val name: String,
  val description: String,
  val action: CustomAction,
  val template: String = "",
  val params: List<CustomParam> = emptyList(),
  /** The app it belongs to, like Obsidian; the Actions tab groups by it. */
  val app: String = "",
  val steps: List<WorkflowStep> = emptyList(),
)

/** A connector file: a named set of actions for one app or job, to import, export and share. */
@Serializable
data class ConnectorPack(
  val name: String,
  val about: String = "",
  val actions: List<CustomTool>,
  /** Package names of the apps it works with, so the app can suggest it when one is installed. */
  val apps: List<String> = emptyList(),
  val version: String = "1",
  val author: String = "",
)

class ToolDraftException(message: String) : Exception(message)

object CustomTools {
  const val MAX_PARAMS = 5
  const val MAX_DESCRIPTION_CHARS = 300
  const val MAX_TEMPLATE_CHARS = 500

  private val toolName = Regex("[a-z][a-z0-9_]{1,39}")
  private val paramName = Regex("[a-z][a-z0-9_]{0,29}")
  private val placeholder = Regex("\\{([^{}]*)\\}")
  private val scheme = Regex("[a-z][a-z0-9+.\\-]*")
  private val unsafeSchemes = setOf("file", "content", "intent", "javascript", "data", "android-app", "jar")
  private val json = Json { ignoreUnknownKeys = true }

  fun placeholders(template: String): List<String> = placeholder.findAll(template).map { it.groupValues[1] }.distinct().toList()

  /** Everything wrong with [tool], in plain words; empty when it can be saved. [takenNames] are the other tools' names. */
  fun problems(tool: CustomTool, takenNames: Set<String>): List<String> = buildList {
    if (!toolName.matches(tool.name)) add("The name must be 2 to 40 small letters, digits or _, starting with a letter.")
    if (tool.name in takenNames) add("Another tool is already called ${tool.name}.")
    if (tool.description.isBlank()) add("Say what the tool does: the model reads this to decide when to use it.")
    if (tool.description.length > MAX_DESCRIPTION_CHARS) add("Keep the description under $MAX_DESCRIPTION_CHARS characters.")
    if (tool.action == CustomAction.WORKFLOW) addAll(Workflows.problems(tool.steps))
    if (tool.action != CustomAction.WORKFLOW && tool.template.isBlank()) add("The command or link is empty.")
    if (tool.template.length > MAX_TEMPLATE_CHARS) add("Keep the command or link under $MAX_TEMPLATE_CHARS characters.")
    if (tool.params.size > MAX_PARAMS) add("A tool can take at most $MAX_PARAMS values.")
    val names = tool.params.map { it.name }
    names.filter { !paramName.matches(it) }.forEach { add("The value name \"$it\" must be small letters, digits or _, starting with a letter.") }
    names.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { add("Two values are called $it.") }
    tool.params.filter { it.description.isBlank() }.forEach { add("Say what ${it.name.ifBlank { "each value" }} is, so the model knows what to give.") }
    val used = if (tool.action == CustomAction.WORKFLOW) Workflows.valuesUsed(tool.steps) else placeholders(tool.template)
    used.filter { it !in names }.forEach { add("{$it} is in the ${what(tool)}, but there's no value called $it.") }
    names.filter { it.isNotBlank() && it !in used }.forEach { add("The value $it isn't used: put {$it} in the ${what(tool)}.") }
    if (tool.template.isNotBlank()) {
      when (tool.action) {
        CustomAction.SHELL -> addAll(shellProblems(tool.template))
        CustomAction.LINK -> addAll(linkProblems(tool.template))
        CustomAction.INTENT -> addAll(intentProblems(tool.template))
        CustomAction.TERMUX -> addAll(termuxProblems(tool.template))
        CustomAction.WORKFLOW -> Unit
      }
    }
  }

  private fun what(tool: CustomTool): String = when (tool.action) {
    CustomAction.SHELL, CustomAction.TERMUX -> "command"
    CustomAction.LINK -> "link"
    CustomAction.INTENT -> "intent"
    CustomAction.WORKFLOW -> "steps"
  }

  private fun intentProblems(template: String): List<String> = when {
    !template.startsWith("intent:") || !template.trimEnd().endsWith(";end") ->
      listOf("An intent is written like intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=com.google.android.keep;end")
    "SEL;" in template || ";selector" in template -> listOf("An intent can't carry a second hidden intent (SEL).")
    else -> emptyList()
  }

  private fun termuxProblems(template: String): List<String> =
    if (Regex("'[^']*\\{[^{}]*\\}[^']*'|\"[^\"]*\\{[^{}]*\\}[^\"]*\"").containsMatchIn(template)) {
      listOf("Don't put quotes around a {value}: the app quotes each value itself.")
    } else {
      emptyList()
    }

  /** The intent: URI with each {value} filled in, encoded so a value can't change the intent's shape. */
  fun intentUri(tool: CustomTool, values: Map<String, String>): String = fill(tool.template, values, Links::encode)

  /** The Termux command as one bash line: the template as written, each {value} put in as one single-quoted word. */
  fun termuxCommand(tool: CustomTool, values: Map<String, String>): String =
    fill(tool.template, values) { "'" + it.replace("'", "'\\''") + "'" }

  private fun shellProblems(template: String): List<String> {
    val words = try {
      ShellPolicy.split(template)
    } catch (e: ToolInputException) {
      return listOf("The command can't be used: ${e.message}.")
    }
    return if (placeholder.containsMatchIn(words.first())) listOf("The command's first word must be fixed, not a value.") else emptyList()
  }

  private fun linkProblems(template: String): List<String> {
    val head = template.substringBefore(':')
    return when {
      ':' !in template || !scheme.matches(head) -> listOf("The link must start with its kind, like https:, tel: or geo:.")
      head in unsafeSchemes -> listOf("$head: links can open private files or code, so they can't be used.")
      else -> emptyList()
    }
  }

  fun spec(tool: CustomTool): ToolSpec = ToolSpec(
    name = tool.name,
    description = tool.description,
    params = tool.params.map { ToolParam(it.name, ParamType.TEXT, it.description) },
    risk = Risk.CHANGE,
    // Off and asking until the user checks it, so losing its saved switches can't turn it on.
    onByDefault = false,
    askFirstByDefault = tool.action != CustomAction.LINK,
    bringsOutsideText = if (tool.action == CustomAction.LINK || tool.action == CustomAction.INTENT) OutsideText.NONE else OutsideText.KEPT,
    sendsOut = when (tool.action) {
      // Termux runs any bash, curl included; a workflow's steps can do anything its tools can.
      CustomAction.LINK, CustomAction.INTENT, CustomAction.TERMUX, CustomAction.WORKFLOW -> { _ -> true }
      CustomAction.SHELL -> { _ -> ShellPolicy.sendsOut(tool.template) }
    },
    needs = when (tool.action) {
      CustomAction.SHELL -> setOf(Need.SHIZUKU)
      CustomAction.TERMUX -> setOf(Need.TERMUX)
      CustomAction.LINK, CustomAction.INTENT, CustomAction.WORKFLOW -> emptySet()
    },
  )

  /** The template's words with each {value} filled in inside its own word, so a value can never add words. */
  fun shellCommand(tool: CustomTool, values: Map<String, String>): List<String> =
    ShellPolicy.split(tool.template).map { word -> fill(word, values) { it } }

  /** The link with each {value} filled in, encoded so a value can't change the link's shape. */
  fun link(tool: CustomTool, values: Map<String, String>): String = fill(tool.template, values, Links::encode)

  private fun fill(text: String, values: Map<String, String>, encode: (String) -> String): String =
    placeholder.replace(text) { match ->
      val name = match.groupValues[1]
      encode(values[name] ?: throw ToolInputException("$name is missing"))
    }

  val kinds = listOf("shell", "link", "intent", "termux")

  /** The app an action belongs to: its own [CustomTool.app], else what its template points at. */
  fun appOf(tool: CustomTool): String {
    if (tool.app.isNotBlank()) return tool.app.trim()
    val template = tool.template
    Regex("package=([\\w.]+)").find(template)?.let { return it.groupValues[1] }
    return when (tool.action) {
      CustomAction.SHELL -> "Phone (shell)"
      CustomAction.TERMUX -> "Termux"
      CustomAction.WORKFLOW -> "Workflows"
      CustomAction.LINK, CustomAction.INTENT -> {
        val afterScheme = template.substringAfter("://", "")
        if (afterScheme.isNotEmpty()) afterScheme.substringBefore('/').substringBefore('?').removePrefix("www.").removePrefix("m.")
        else template.substringBefore(':').ifEmpty { "Links" }
      }
    }
  }

  val makeAction = ToolSpec(
    name = "make_action",
    description = "Makes a new action the user asks for, saved switched off until they check it. Make it right away and " +
      "pick its name yourself: don't ask for values, they're filled in each time it's used. Put {name} in the " +
      "template where each value goes. kind link opens a web or app link, like https://www.youtube.com/results?search_query={query}; " +
      "intent sends text to an app, like intent:#Intent;action=android.intent.action.SEND;type=text/plain;" +
      "S.android.intent.extra.TEXT={text};package=com.google.android.keep;end; shell runs an Android shell command, like " +
      "settings get global {name}; termux runs a bash command in Termux. Use explore_app first to see what an app accepts. " +
      "For several steps in a row, use make_workflow.",
    params = listOf(
      ToolParam("name", ParamType.TEXT, "Small letters and _, like add_to_keep."),
      ToolParam("description", ParamType.TEXT, "One sentence on what it does, for you to read later."),
      ToolParam("kind", ParamType.TEXT, "How it runs.", choices = kinds),
      ToolParam("template", ParamType.TEXT, "The command, link or intent, with {name} for each value."),
      ToolParam("values", ParamType.TEXT_LIST, "The names of the values in the template, like text.", required = false),
      ToolParam("app", ParamType.TEXT, "The app it's for, like Keep.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  const val SWITCH_ON_ACTION = "switch_on_action"

  /** Asks the user to switch on an action; its description names the ones that are off now, so the model knows them. */
  fun switchOnAction(switchedOff: List<CustomTool>): ToolSpec = ToolSpec(
    name = SWITCH_ON_ACTION,
    description = "Asks the user to switch on one of their actions that is switched off, so you can use it. Use it when " +
      "the user asks to use or turn on an action you don't have. " +
      if (switchedOff.isEmpty()) "No action is switched off now." else
        "Switched off now: ${switchedOff.joinToString("; ") { "${it.name} (${it.description.trim().trimEnd('.')})" }}.",
    params = listOf(ToolParam("name", ParamType.TEXT, "The action's name, like add_to_keep.")),
    risk = Risk.CHANGE,
  )

  /** The action [makeAction] was asked for. */
  fun fromRequest(name: String, description: String, kind: String, template: String, values: List<String>, app: String = ""): CustomTool {
    val head = template.trim().substringBefore(':').lowercase()
    val action = when {
      // A small model sometimes names the wrong kind for a template that plainly is one; trust the template.
      head == "intent" -> CustomAction.INTENT
      head in setOf("http", "https", "tel", "geo", "mailto", "spotify", "vnd.youtube") -> CustomAction.LINK
      else -> null
    } ?: when (kind.trim().lowercase()) {
      "shell" -> CustomAction.SHELL
      "link" -> CustomAction.LINK
      "intent" -> CustomAction.INTENT
      "termux" -> CustomAction.TERMUX
      else -> throw ToolInputException("kind must be one of ${kinds.joinToString()}, got \"$kind\"")
    }
    val names = values.map { it.trim().removePrefix("{").removeSuffix("}") }.filter { it.isNotEmpty() }.ifEmpty { placeholders(template) }
    val cleanTemplate = template.trim().let { if (action == CustomAction.INTENT) it.trimEnd(';') else it }
    return CustomTool(name.trim(), description.trim(), action, cleanTemplate, names.map { CustomParam(it, "The ${it.replace('_', ' ')}.") }, app.trim())
  }

  const val DRAFT_INSTRUCTIONS =
    "You write tools for an assistant on an Android phone. Reply with one JSON object and nothing else, in this form:\n" +
      "{\"name\": \"...\", \"description\": \"...\", \"action\": \"shell\", \"template\": \"...\", " +
      "\"params\": [{\"name\": \"...\", \"description\": \"...\"}]}\n" +
      "name: 2 to 40 small letters, digits or _. description: one sentence on what the tool does, written for the assistant. " +
      "action: \"shell\" runs one Android shell command with adb access, like settings, dumpsys, getprop, cmd, am, pm or svc, " +
      "with no pipes, ; or &&. action \"link\" opens a link, like https:, tel:, geo: or an app's own link. " +
      "action \"intent\" sends an Android intent written as an intent: URI, like " +
      "intent:#Intent;action=android.intent.action.SEND;type=text/plain;S.android.intent.extra.TEXT={text};package=com.google.android.keep;end. " +
      "action \"termux\" runs a bash command in the Termux app, like curl -s wttr.in/{city}?format=3. " +
      "template: the command or link, with {value_name} wherever a value from the user goes. " +
      "params: the values the user must give, at most 5; [] when none.\n" +
      "To open a web page or search a site or app, use \"link\" with its web address, not am start.\n" +
      "Example: {\"name\": \"wifi_ip\", \"description\": \"Tells the phone's Wi-Fi IP address.\", \"action\": \"shell\", " +
      "\"template\": \"ip -4 addr show wlan0\", \"params\": []}\n" +
      "Example: {\"name\": \"maps_search\", \"description\": \"Searches for a place in the map app.\", \"action\": \"link\", " +
      "\"template\": \"https://www.google.com/maps/search/?api=1&query={place}\", " +
      "\"params\": [{\"name\": \"place\", \"description\": \"The place to search for.\"}]}"

  fun parseDraft(reply: String): CustomTool {
    val start = reply.indexOf('{')
    val end = reply.lastIndexOf('}')
    if (start < 0 || end <= start) throw ToolDraftException("The model didn't write a tool. It said: ${reply.trim().take(200)}")
    return try {
      json.decodeFromString<CustomTool>(reply.substring(start, end + 1))
    } catch (e: SerializationException) {
      throw ToolDraftException("The model's tool couldn't be read (${e.message?.lineSequence()?.first()}). Try again, or fill it in yourself.")
    } catch (e: IllegalArgumentException) {
      throw ToolDraftException("The model's tool couldn't be read (${e.message?.lineSequence()?.first()}). Try again, or fill it in yourself.")
    }
  }

  fun encodeAll(tools: List<CustomTool>): String = prettyJson.encodeToString(tools)

  fun decodeAll(text: String): List<CustomTool> = json.decodeFromString(text)

  fun decodePack(text: String): ConnectorPack = try {
    json.decodeFromString(text)
  } catch (e: SerializationException) {
    throw ToolDraftException("This isn't a connector file the app can read (${e.message?.lineSequence()?.first()}).")
  } catch (e: IllegalArgumentException) {
    throw ToolDraftException("This isn't a connector file the app can read (${e.message?.lineSequence()?.first()}).")
  }

  fun encodePack(pack: ConnectorPack): String = prettyJson.encodeToString(pack)

  private val prettyJson = Json { prettyPrint = true }
}
