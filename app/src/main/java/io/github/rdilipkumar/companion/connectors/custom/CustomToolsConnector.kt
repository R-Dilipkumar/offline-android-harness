package io.github.rdilipkumar.companion.connectors.custom

import android.util.Log
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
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
    java.nio.file.Files.move(part.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE)
    _tools.value = tools
  }
}

class CustomToolsConnector(
  private val store: CustomToolStore,
  private val runner: ActionRunner,
  /** Every tool name in use, so a new tool can't take one. */
  private val takenNames: () -> Set<String>,
  /** The calls that worked in this chat, so only steps that ran can be saved. */
  private val tried: () -> List<ToolCall>,
) : Connector {
  override val id = "custom"
  override val title = "Your tools"
  override val description =
    "Tools you or the chat made from the built-in ones: steps in order, with blanks filled in each time. Each asks you " +
      "the first time it runs."
  override val onByDefault = true
  override val toolsChangeOften = true

  override val tools: List<Tool>
    get() = listOf(Tool(Workflows.saveTool) { saveTool(it) }) +
      store.tools.value.map { tool -> Tool(CustomTools.spec(tool)) { runner.run(tool, it) } }

  private fun saveTool(arguments: ToolArguments): String {
    val steps = arguments.textList("steps").map(Workflows::parseStep)
    val draft = CustomTool(
      name = arguments.text("name").trim(),
      description = arguments.text("description").trim(),
      app = arguments.textOrNull("app").orEmpty(),
      steps = steps,
    )
    val tool = draft.copy(params = Workflows.valuesUsed(steps).map { CustomParam(it, "The ${it.replace('_', ' ')}.") })
    store.tools.value.firstOrNull { it.name == tool.name }?.let { existing ->
      if (existing.steps == tool.steps) return "${existing.name} is already saved and does just that: use it."
      throw ToolInputException("A tool called ${existing.name} already does something else (${existing.description}). Pick another name.")
    }
    val unknown = steps.map { it.tool }.filter { it !in takenNames() }
    if (unknown.isNotEmpty()) throw ToolInputException("No tool is called ${unknown.distinct().joinToString()}. Steps use your tools by name.")
    val worked = tried()
    val untried = Workflows.untried(steps, worked)
    if (untried.isNotEmpty()) {
      throw ToolInputException(
        untried.joinToString(" ") { index ->
          "Step ${index + 1} (${Workflows.formatStep(steps[index])}) hasn't worked in this chat yet." +
            (Workflows.workedCallLike(steps[index], worked)?.let { " The ${steps[index].tool} call that worked was: $it." } ?: "")
        } +
          " Run each step with its tool first, then save the ones that worked, with the same values.",
      )
    }
    val problems = CustomTools.problems(tool, takenNames())
    if (problems.isNotEmpty()) throw ToolInputException(problems.joinToString(" "))
    try {
      store.save(tool, replacing = null)
    } catch (e: IOException) {
      throw ToolFailure("It couldn't be saved: ${e.message}")
    }
    val blanks = tool.params.joinToString { it.name }
    return "Saved ${tool.name}${if (blanks.isEmpty()) "" else " (fills in: $blanks)"}. Next time use ${tool.name}. Tell the user its name."
  }
}
