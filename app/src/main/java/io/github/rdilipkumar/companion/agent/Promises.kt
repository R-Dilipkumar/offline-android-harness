package io.github.rdilipkumar.companion.agent

object Promises {
  private val promise = Regex(
    "^\\s*(I will|I'll|I am going to|I'm going to|Let me)\\s+(remember|save|note|write|add|put|set|start|open|search|" +
      "look|check|find|turn|switch|close|tap|read|scroll|type|tick|mark)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val need = Regex("^\\s*I need to (see|know|check|look|read)\\b", RegexOption.IGNORE_CASE)

  fun isPromise(reply: String): Boolean = promise.containsMatchIn(reply) || need.containsMatchIn(reply)
}
