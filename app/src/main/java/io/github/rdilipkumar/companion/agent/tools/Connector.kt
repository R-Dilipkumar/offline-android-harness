package io.github.rdilipkumar.companion.agent.tools

class Tool(val spec: ToolSpec, val run: suspend (ToolArguments) -> String)

interface Connector {
  val id: String
  val title: String
  val description: String
  val onByDefault: Boolean
  val tools: List<Tool>

  suspend fun promptAddition(): String? = null

  suspend fun onReplyStarted() {}

  suspend fun onReplyFinished(request: String, reply: String, actions: List<String>) {}
}
