package io.github.rdilipkumar.companion.agent.tools

object ToolResults {
  const val SCREEN_START = "Screen now"

  fun forHistory(result: String): String {
    val start = if (result.startsWith(SCREEN_START)) 0 else result.indexOf("\n$SCREEN_START")
    if (start < 0) return result
    return result.substring(0, start).trim().ifEmpty { "Read the screen." }
  }

  /** The first line of [result], at most [maxChars] long: what an old step leaves in the chat. */
  fun oneLine(result: String, maxChars: Int): String {
    val first = result.lineSequence().firstOrNull { it.isNotBlank() }.orEmpty().trim()
    return if (first.length > maxChars) first.take(maxChars) + "…" else first
  }
}
