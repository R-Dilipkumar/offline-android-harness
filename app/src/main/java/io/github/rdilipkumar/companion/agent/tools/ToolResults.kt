package io.github.rdilipkumar.companion.agent.tools

object ToolResults {
  const val SCREEN_START = "Screen now"

  fun forHistory(result: String): String {
    val start = if (result.startsWith(SCREEN_START)) 0 else result.indexOf("\n$SCREEN_START")
    if (start < 0) return result
    return result.substring(0, start).trim().ifEmpty { "Read the screen." }
  }
}
