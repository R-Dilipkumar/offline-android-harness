package io.github.rdilipkumar.companion.agent.tools

import android.util.Log
import io.github.rdilipkumar.companion.agent.GemmaPrompt
import io.github.rdilipkumar.companion.settings.AppSettings
import java.io.IOException

private const val TAG = "Companion"

class Connectors(val all: List<Connector>, private val settings: AppSettings) {
  init {
    val names = all.flatMap { connector -> connector.tools.map { it.spec.name } }
    val repeated = names.groupBy { it }.filterValues { it.size > 1 }.keys
    require(repeated.isEmpty()) { "Two connectors offer tools with the same name: $repeated" }
    require(all.map { it.id }.toSet().size == all.size) { "Two connectors share an id" }
  }

  fun isOn(connector: Connector): Boolean = settings.isConnectorOn(connector.id, connector.onByDefault)

  /** The tools of the connectors that are on, as the model would see them, whether each tool is switched on or not. */
  fun availableTools(): List<Tool> = all.filter(::isOn).flatMap { it.tools }.distinctBy { it.spec.name }.map(::asConfigured)

  fun enabledTools(): List<Tool> = availableTools().filter { settings.toolConfig(it.spec.name).isOn(it.spec) }

  fun allToolNames(): Set<String> = all.flatMap { connector -> connector.tools.map { it.spec.name } }.toSet()

  private fun asConfigured(tool: Tool): Tool =
    settings.toolConfig(tool.spec.name).description?.let { Tool(tool.spec.copy(description = it), tool.run) } ?: tool

  suspend fun promptAdditions(): String = all.filter(::isOn).mapNotNull { connector ->
    try {
      connector.promptAddition()
    } catch (e: IOException) {
      Log.w(TAG, "${connector.title} could not add to the instructions", e)
      null
    }
  }.joinToString("\n\n")

  suspend fun memoryNotes(): String = all.filter(::isOn).mapNotNull { connector ->
    try {
      connector.memoryNote()
    } catch (e: IOException) {
      Log.w(TAG, "${connector.title} could not add its notes to the instructions", e)
      null
    }
  }.joinToString("\n\n")

  fun oftenChangedToolNames(): Set<String> = all.filter { it.toolsChangeOften }.flatMap { c -> c.tools.map { it.spec.name } }.toSet()

  suspend fun replyStarted() = all.filter(::isOn).forEach { it.onReplyStarted() }

  suspend fun requestContext(): List<GemmaPrompt.ToolUse> = all.filter(::isOn).mapNotNull { it.requestContext() }

  suspend fun replyFinished(request: String, reply: String, actions: List<String>): List<String> =
    all.filter(::isOn).mapNotNull { connector ->
      try {
        connector.onReplyFinished(request, reply, actions)
        null
      } catch (e: IOException) {
        Log.e(TAG, "${connector.title} failed after the reply", e)
        "${connector.title}: ${e.message}"
      }
    }
}
