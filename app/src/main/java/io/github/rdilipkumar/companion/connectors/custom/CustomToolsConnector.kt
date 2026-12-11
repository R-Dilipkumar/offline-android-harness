package io.github.rdilipkumar.companion.connectors.custom

import android.content.Intent
import android.net.Uri
import android.util.Log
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

class CustomToolsConnector(
  private val store: CustomToolStore,
  private val shell: ShellRunner,
  private val opener: ScreenOpener,
  private val termux: TermuxRunner,
  /** Every tool name in use, so a made action can't take one. */
  private val takenNames: () -> Set<String>,
  /** Keeps a made action switched off and asking first until the user checks it. */
  private val keepOff: (String) -> Unit,
) : Connector {
  override val id = "custom"
  override val title = "Your actions"
  override val description =
    "Actions you or the model made, like \"add to Keep\". Each one runs one shell command through Shizuku (under the " +
      "Shell's safety rules), opens one link, sends one intent to another app, or runs one command in Termux."
  override val onByDefault = true
  override val toolsChangeOften = true

  private val ownPackage = "io.github.rdilipkumar.companion"

  override val tools: List<Tool>
    get() = listOf(Tool(CustomTools.makeAction) { make(it) }) +
      store.tools.value.map { tool -> Tool(CustomTools.spec(tool)) { run(tool, it) } }

  private fun make(arguments: ToolArguments): String {
    val tool = CustomTools.fromRequest(
      arguments.text("name"),
      arguments.text("description"),
      arguments.text("kind"),
      arguments.text("template"),
      arguments.textListOrEmpty("values"),
    )
    val problems = CustomTools.problems(tool, takenNames())
    if (problems.isNotEmpty()) throw ToolInputException(problems.joinToString(" "))
    keepOff(tool.name)
    try {
      store.save(tool, replacing = null)
    } catch (e: IOException) {
      throw ToolFailure("The action couldn't be saved: ${e.message}")
    }
    return "Made the action ${tool.name}. It's switched off: the user checks it and switches it on in Abilities, under Your actions."
  }

  suspend fun run(tool: CustomTool, arguments: ToolArguments): String {
    val values = tool.params.associate { it.name to arguments.text(it.name) }
    return when (tool.action) {
      CustomAction.SHELL -> shell.run(CustomTools.shellCommand(tool, values), find = null)
      CustomAction.LINK -> {
        val link = CustomTools.link(tool, values)
        opener.start(Intent(Intent.ACTION_VIEW, Uri.parse(link)), "No app on this phone can open $link.", expectScreen = true)
        "Opened $link."
      }
      CustomAction.INTENT -> {
        val intent = try {
          Intent.parseUri(CustomTools.intentUri(tool, values), Intent.URI_INTENT_SCHEME)
        } catch (e: java.net.URISyntaxException) {
          throw ToolFailure("The action's intent can't be read: ${e.message}")
        }
        if (intent.selector != null || intent.component?.packageName == ownPackage || intent.`package` == ownPackage) {
          throw ToolFailure("An action can't point back into this app or carry a hidden intent.")
        }
        val target = intent.`package` ?: intent.component?.packageName ?: "an app"
        opener.start(intent, "No app on this phone takes this intent ($target).", expectScreen = true)
        "Sent it to $target."
      }
      CustomAction.TERMUX -> termux.run(CustomTools.termuxCommand(tool, values))
    }
  }
}
