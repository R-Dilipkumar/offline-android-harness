package io.github.rdilipkumar.companion.agent

object Promises {
  private val promise = Regex(
    "^\\s*(I will|I'll|I’ll|I am going to|I'm going to|I’m going to|Let me|I can now|Now I can|Next I'll|Next, I'll)\\s+" +
      "(remember|save|note|write|add|put|set|start|open|search|look|check|find|turn|switch|close|tap|read|scroll|type|" +
      "tick|mark|make|create|send|share)\\b",
    RegexOption.IGNORE_CASE,
  )
  /** "I can search your notes for that." An offer to do it now, not a list of what it can do. */
  private val offer = Regex(
    "^\\s*I can (search|check|look|find|read|add|set|open|send|save|turn|play|pause)\\b[^.?!]*\\bfor (you|that|it|this)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val needsScreen = Regex("^\\s*I need to (see|know|check|look at|read)\\b[^.?!]*\\bscreen\\b", RegexOption.IGNORE_CASE)
  /** "I need to find the Todoist app first": a step one of its tools does, said instead of done. */
  private val needsLookUp = Regex(
    "^\\s*(?:first,?\\s*)?I need to (?:first\\s+)?(?:find|look up|look for|look inside|search|explore|check (?:the|your|if|whether|what))\\b" +
      "|^\\s*I need to know (?:which app|what app|where)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val holdsBack = Regex("\\?|\\b(can't|can’t|cannot|can not|unable|don't|don’t|do not)\\b", RegexOption.IGNORE_CASE)

  private val refusesToAct = Regex(
    "^\\s*(?:(?:sorry|i'm sorry|i’m sorry|unfortunately)[,.!]?\\s*)?I(?:\\s+|'|’)(?:" +
      "(?:can't|can’t|cannot|can not|am unable to|m unable to|am not able to|m not able to)\\s+(?:directly\\s+)?" +
      "(?:open|see|check|access|read|tell|turn|set|change|find|get|know|control|send|call|make|look|show|play|pause|" +
      "switch|take|lock|copy|write|delete|close|view)\\b" +
      "|(?:don't|don’t|do not) have access to\\b)",
    RegexOption.IGNORE_CASE,
  )

  private val doneClaim = Regex(
    "^\\s*(?:(?:done|okay|ok|sure|got it)[,.!]?\\s*)?I(?:\\s+have|'ve|’ve)?\\s+(?:just\\s+)?(?:saved|remembered|noted|stored|" +
      "added|written|wrote|set|turned|switched|opened|ticked|checked off|deleted|sent|changed|put)\\b",
    RegexOption.IGNORE_CASE,
  )

  /** "I have saved that": the model says it did something, though it made no tool call that could have done it. */
  private val passiveDoneClaim = Regex(
    "\\b(?:was|were|has been|have been|is now)\\s+(?:created|made|saved|added|set|sent|turned on|turned off|opened|deleted|done)\\b",
    RegexOption.IGNORE_CASE,
  )

  fun claimsDone(reply: String): Boolean = doneClaim.containsMatchIn(reply) || passiveDoneClaim.containsMatchIn(reply)

  /** "I can't open the camera": the model thinks it lacks an ability that one of its tools may well have. */
  fun isRefusalToAct(reply: String): Boolean = refusesToAct.containsMatchIn(reply)

  /** Each sentence is checked: "I found what Keep accepts. I can now make the action." promises in its second one. */
  fun isPromise(reply: String): Boolean =
    !holdsBack.containsMatchIn(reply) &&
      reply.split(Regex("(?<=[.!])\\s+")).any { promise.containsMatchIn(it) || needsScreen.containsMatchIn(it) || needsLookUp.containsMatchIn(it) || offer.containsMatchIn(it) }
}
