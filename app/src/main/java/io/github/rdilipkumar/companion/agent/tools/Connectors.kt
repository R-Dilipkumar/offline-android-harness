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

  fun enabledTools(): List<Tool> = all.filter(::isOn).flatMap { it.tools }

  suspend fun promptAdditions(): String = all.filter(::isOn).mapNotNull { connector ->
    try {
      connector.promptAddition()
    } catch (e: IOException) {
      Log.w(TAG, "${connector.title} could not add to the instructions", e)
      null
    }
  }.joinToString("\n\n")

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
