package io.github.rdilipkumar.companion.agent.tools

import io.github.rdilipkumar.companion.agent.GemmaPrompt

class Tool(val spec: ToolSpec, val run: suspend (ToolArguments) -> String)

interface Connector {
  val id: String
  val title: String
  val description: String
  val onByDefault: Boolean
  val tools: List<Tool>

  suspend fun promptAddition(): String? = null

  suspend fun onReplyStarted() {}

  suspend fun requestContext(): GemmaPrompt.ToolUse? = null

  suspend fun onReplyFinished(request: String, reply: String, actions: List<String>) {}
}
