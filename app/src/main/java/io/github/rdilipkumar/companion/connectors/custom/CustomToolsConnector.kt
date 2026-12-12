package io.github.rdilipkumar.companion.connectors.custom

import android.content.Intent
import android.net.Uri
import android.util.Log
import io.github.rdilipkumar.companion.agent.Approvals
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.connectors.apps.ScreenOpener
import io.github.rdilipkumar.companion.connectors.shell.ShellRunner
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException

private const val TAG = "Companion"

/** The user's own tools, kept as JSON in [file]. A file that can't be read is left alone and reported, never overwritten. */
class CustomToolStore(private val file: File) {
  private val _tools = MutableStateFlow<List<CustomTool>>(emptyList())
  val tools: StateFlow<List<CustomTool>> = _tools.asStateFlow()

  private val _loadError = MutableStateFlow<String?>(null)
  val loadError: StateFlow<String?> = _loadError.asStateFlow()

  init {
    if (file.exists()) {
      try {
        _tools.value = CustomTools.decodeAll(file.readText())
      } catch (e: SerializationException) {
        reportUnreadable(e)
      } catch (e: IllegalArgumentException) {
        reportUnreadable(e)
      } catch (e: IOException) {
        reportUnreadable(e)
      }
    }
  }

  private fun reportUnreadable(e: Exception) {
    Log.e(TAG, "Your tools file ${file.path} couldn't be read", e)
    _loadError.value = "Your tools file couldn't be read, so it was left as it is: ${file.path} (${e.message?.lineSequence()?.first()})"
  }

  /** Saves [tool], replacing the tool called [replacing] when editing one. */
  fun save(tool: CustomTool, replacing: String?) {
    val kept = _tools.value.filter { it.name != replacing && it.name != tool.name }
    write(kept + tool)
  }

  fun delete(name: String) = write(_tools.value.filter { it.name != name })

  private fun write(tools: List<CustomTool>) {
    if (_loadError.value != null && file.exists()) {
      val keep = File(file.parentFile, "${file.name}.unreadable")
      if (!file.renameTo(keep)) throw IOException("The unreadable tools file couldn't be put aside as ${keep.name}")
      _loadError.value = null
    }
    val part = File(file.parentFile, "${file.name}.part")
    part.writeText(CustomTools.encodeAll(tools))
    if (!part.renameTo(file)) throw IOException("Your tools couldn't be saved to ${file.path}")
    _tools.value = tools
  }
}

/** What the actions connector needs to know about switches, kept in the settings, and about connector files. */
class ActionSwitches(
  val isOn: (CustomTool) -> Boolean,
  /** Switches an action on, after the user said yes. */
  val switchOn: (String) -> Unit,
  /** The actions of the connector files that are switched on as a whole. */
  val fromConnectorFiles: () -> List<CustomTool>,
)

class CustomToolsConnector(
  private val store: CustomToolStore,
  private val runner: ActionRunner,
  /** Every tool name in use, so a made action can't take one. */
  private val takenNames: () -> Set<String>,
  /** Keeps a made action switched off and asking first until the user checks it. */
  private val keepOff: (String) -> Unit,
  private val approvals: Approvals,
  private val switches: ActionSwitches,
) : Connector {
  override val id = "custom"
  override val title = "Your actions"
  override val description =
    "Actions and workflows you or the model made. An action runs one shell command through Shizuku (under the Shell's " +
      "safety rules), opens one link, sends one intent to another app, or runs one command in Termux. A workflow runs " +
      "steps in order."
  override val onByDefault = true
  override val toolsChangeOften = true


  override val tools: List<Tool>
    get() = listOf(
      Tool(Workflows.findAction) { find(it.text("words")) },
      Tool(CustomTools.makeAction) { make(it) },
      Tool(Workflows.makeWorkflow) { makeWorkflow(it) },
      Tool(CustomTools.switchOnAction(switchedOff())) { switchOn(it.text("name")) },
    ) + store.tools.value.map { tool -> Tool(CustomTools.spec(tool)) { runner.run(tool, it) } }

  private fun allActions(): List<CustomTool> = store.tools.value + switches.fromConnectorFiles()

  private fun switchedOff(): List<CustomTool> = allActions().filterNot(switches.isOn)

  private fun make(arguments: ToolArguments): String {
    val tool = CustomTools.fromRequest(
      arguments.text("name"),
      arguments.text("description"),
      arguments.text("kind"),
      arguments.text("template"),
      arguments.textListOrEmpty("values"),
      arguments.textOrNull("app").orEmpty(),
    )
    allActions().firstOrNull { it.name == tool.name }?.let { existing -> return alreadyThere(existing, tool) }
    save(tool)
    return "Made the action ${tool.name}. It's switched off: call $SWITCH_ON to ask the user to switch it on, then use it."
  }

  private fun makeWorkflow(arguments: ToolArguments): String {
    val steps = arguments.textList("steps").map(Workflows::parseStep)
    val draft = CustomTool(
      name = arguments.text("name").trim(),
      description = arguments.text("description").trim(),
      action = CustomAction.WORKFLOW,
      app = arguments.textOrNull("app").orEmpty(),
      steps = steps,
    )
    val tool = draft.copy(params = Workflows.valuesUsed(steps).map { CustomParam(it, "The ${it.replace('_', ' ')}.") })
    allActions().firstOrNull { it.name == tool.name }?.let { existing -> return alreadyThere(existing, tool) }
    val unknown = steps.map { it.tool }.filter { it !in takenNames() }
    if (unknown.isNotEmpty()) throw ToolInputException("No tool or action is called ${unknown.distinct().joinToString()}. Steps can use your tools and saved actions.")
    save(tool)
    return "Made the workflow ${tool.name} (${steps.size} steps). It's switched off: call $SWITCH_ON to ask the user to switch it on, then use it."
  }

  private fun save(tool: CustomTool) {
    val problems = CustomTools.problems(tool, takenNames())
    if (problems.isNotEmpty()) throw ToolInputException(problems.joinToString(" "))
    keepOff(tool.name)
    try {
      store.save(tool, replacing = null)
    } catch (e: IOException) {
      throw ToolFailure("It couldn't be saved: ${e.message}")
    }
  }

  private fun find(words: String): String {
    val wanted = words.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 2 && it !in FILLER }
    val scored = allActions().map { action ->
      val text = "${action.name.replace('_', ' ')} ${action.description} ${CustomTools.appOf(action)}".lowercase()
      action to wanted.count { it in text }
    }.filter { it.second > 0 }.sortedByDescending { it.second }.take(MAX_FOUND)
    if (scored.isEmpty()) {
      return "No saved action or workflow matches \"$words\". Find a way with explore_app and your tools, and when one works, " +
        "save it with make_action or make_workflow."
    }
    return "Saved actions that may fit:\n" + scored.joinToString("\n") { (action, _) ->
      val values = action.params.joinToString { it.name }.ifEmpty { "none" }
      val kind = if (action.action == CustomAction.WORKFLOW) "workflow" else "action"
      "- ${action.name} ($kind for ${CustomTools.appOf(action)}, ${if (switches.isOn(action)) "on" else "off"}): ${action.description} Values: $values."
    } + if (scored.any { !switches.isOn(it.first) }) "\nOne that's off needs $SWITCH_ON first." else ""
  }

  /** The model made an action that exists already: say how to use it, instead of a bare refusal. */
  private fun alreadyThere(existing: CustomTool, wanted: CustomTool): String {
    val state = if (switches.isOn(existing)) {
      "It's switched on, so use it now."
    } else {
      "It's switched off: call ${CustomTools.SWITCH_ON_ACTION} with name ${existing.name} to ask the user to switch it on."
    }
    if (existing.action == wanted.action && existing.template.trim() == wanted.template.trim() && existing.steps == wanted.steps) {
      return "The action ${existing.name} already exists and does just that. $state"
    }
    throw ToolInputException(
      "An action called ${existing.name} already exists and does something else (${existing.description}). $state " +
        "To make a different one, pick another name.",
    )
  }

  private suspend fun switchOn(name: String): String {
    val action = allActions().firstOrNull { it.name == name.trim() } ?: throw ToolInputException(
      "There's no action called $name. " + switchedOff().let { off ->
        if (off.isEmpty()) "No action is switched off." else "Switched off now: ${off.joinToString { it.name }}."
      },
    )
    if (switches.isOn(action)) return "${action.name} is already switched on: use it now."
    val question = "Switch on the action ${action.name}? ${action.description} It runs: ${action.template}"
    if (!approvals.ask(question, always = true)) throw ToolFailure("The user kept ${action.name} switched off.")
    switches.switchOn(action.name)
    return "Switched on ${action.name}. Use it now with the values it needs."
  }

  suspend fun run(tool: CustomTool, arguments: ToolArguments): String = runner.run(tool, arguments)

  private companion object {
    const val MAX_FOUND = 6
    val FILLER = setOf("the", "and", "for", "from", "with", "my", "your", "can", "you", "app", "into", "that", "this", "please")
    const val SWITCH_ON = CustomTools.SWITCH_ON_ACTION
  }
}
