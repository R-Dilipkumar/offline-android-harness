package io.github.rdilipkumar.companion.connectors.custom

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
}

@Serializable
data class CustomParam(val name: String, val description: String)

/** A tool the user made: one shell command or one link, with {name} where each value the model gives goes. */
@Serializable
data class CustomTool(
  val name: String,
  val description: String,
  val action: CustomAction,
  val template: String,
  val params: List<CustomParam> = emptyList(),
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
    if (tool.template.isBlank()) add("The command or link is empty.")
    if (tool.template.length > MAX_TEMPLATE_CHARS) add("Keep the command or link under $MAX_TEMPLATE_CHARS characters.")
    if (tool.params.size > MAX_PARAMS) add("A tool can take at most $MAX_PARAMS values.")
    val names = tool.params.map { it.name }
    names.filter { !paramName.matches(it) }.forEach { add("The value name \"$it\" must be small letters, digits or _, starting with a letter.") }
    names.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { add("Two values are called $it.") }
    tool.params.filter { it.description.isBlank() }.forEach { add("Say what ${it.name.ifBlank { "each value" }} is, so the model knows what to give.") }
    val used = placeholders(tool.template)
    used.filter { it !in names }.forEach { add("{$it} is in the ${what(tool)}, but there's no value called $it.") }
    names.filter { it.isNotBlank() && it !in used }.forEach { add("The value $it isn't used: put {$it} in the ${what(tool)}.") }
    if (tool.template.isNotBlank()) {
      when (tool.action) {
        CustomAction.SHELL -> addAll(shellProblems(tool.template))
        CustomAction.LINK -> addAll(linkProblems(tool.template))
      }
    }
  }

  private fun what(tool: CustomTool): String = if (tool.action == CustomAction.SHELL) "command" else "link"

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

  const val DRAFT_INSTRUCTIONS =
    "You write tools for an assistant on an Android phone. Reply with one JSON object and nothing else, in this form:\n" +
      "{\"name\": \"...\", \"description\": \"...\", \"action\": \"shell\", \"template\": \"...\", " +
      "\"params\": [{\"name\": \"...\", \"description\": \"...\"}]}\n" +
      "name: 2 to 40 small letters, digits or _. description: one sentence on what the tool does, written for the assistant. " +
      "action: \"shell\" runs one Android shell command with adb access, like settings, dumpsys, getprop, cmd, am, pm or svc, " +
      "with no pipes, ; or &&. action \"link\" opens a link, like https:, tel:, geo: or an app's own link. " +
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

  private val prettyJson = Json { prettyPrint = true }
}
