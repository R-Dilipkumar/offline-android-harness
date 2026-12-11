package io.github.rdilipkumar.companion.connectors.custom

import android.content.Intent
import android.net.Uri
import android.util.Log
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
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
) : Connector {
  override val id = "custom"
  override val title = "Your actions"
  override val description =
    "Actions you made yourself, like \"turn on reading mode\". Each one runs one shell command through Shizuku, under " +
      "the same safety rules as the Shell, or opens one link."
  override val onByDefault = true
  override val toolsChangeOften = true

  override val tools: List<Tool>
    get() = store.tools.value.map { tool -> Tool(CustomTools.spec(tool)) { run(tool, it) } }

  suspend fun run(tool: CustomTool, arguments: ToolArguments): String {
    val values = tool.params.associate { it.name to arguments.text(it.name) }
    return when (tool.action) {
      CustomAction.SHELL -> shell.run(CustomTools.shellCommand(tool, values), find = null)
      CustomAction.LINK -> {
        val link = CustomTools.link(tool, values)
        opener.start(Intent(Intent.ACTION_VIEW, Uri.parse(link)), "No app on this phone can open $link.", expectScreen = true)
        "Opened $link."
      }
    }
  }
}
