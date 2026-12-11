package io.github.rdilipkumar.companion.agent.tools

import io.github.rdilipkumar.companion.agent.GemmaPrompt

class Tool(val spec: ToolSpec, val run: suspend (ToolArguments) -> String)

interface Connector {
  val id: String
  val title: String
  val description: String
  val onByDefault: Boolean
  val tools: List<Tool>

  /** Guidance added to the instructions. It should rarely change: changing it makes the model re-read everything. */
  suspend fun promptAddition(): String? = null

  /** Notes that change often, like facts about the user. They go at the very end of the instructions, quick to re-read. */
  suspend fun memoryNote(): String? = null

  /** Its tools change often (the user's own tools), so they go last in the instructions too. */
  val toolsChangeOften: Boolean get() = false

  suspend fun onReplyStarted() {}

  suspend fun requestContext(): GemmaPrompt.ToolUse? = null

  suspend fun onReplyFinished(request: String, reply: String, actions: List<String>) {}
}
