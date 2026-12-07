package io.github.rdilipkumar.companion.agent

object Promises {
  private val promise = Regex(
    "^\\s*(I will|I'll|I’ll|I am going to|I'm going to|I’m going to|Let me)\\s+(remember|save|note|write|add|put|set|" +
      "start|open|search|look|check|find|turn|switch|close|tap|read|scroll|type|tick|mark)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val needsScreen = Regex("^\\s*I need to (see|know|check|look at|read)\\b[^.?!]*\\bscreen\\b", RegexOption.IGNORE_CASE)
  private val holdsBack = Regex("\\?|\\b(can't|can’t|cannot|can not|unable|don't|don’t|do not)\\b", RegexOption.IGNORE_CASE)

  fun isPromise(reply: String): Boolean =
    !holdsBack.containsMatchIn(reply) && (promise.containsMatchIn(reply) || needsScreen.containsMatchIn(reply))
}
