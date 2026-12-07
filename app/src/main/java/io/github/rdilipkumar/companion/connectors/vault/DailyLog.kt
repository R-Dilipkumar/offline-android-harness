package io.github.rdilipkumar.companion.connectors.vault

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

object DailyLog {
  const val FOLDER = "Companion/Logs"
  private const val MAX_SAID_CHARS = 300
  private const val MAX_DID_CHARS = 200

  fun path(day: LocalDate): String = "$FOLDER/${day.format(DateTimeFormatter.ISO_LOCAL_DATE)}.md"

  fun header(day: LocalDate): String = "# ${day.format(DateTimeFormatter.ISO_LOCAL_DATE)}\n\n"

  fun entry(time: LocalTime, request: String, actions: List<String>, reply: String): String = buildString {
    append("- ").append(time.format(DateTimeFormatter.ofPattern("HH:mm"))).append(" **You:** ").append(oneLine(request)).append('\n')
    actions.forEach { action ->
      val did = oneLine(action)
      append("  - Did: ").append(if (did.length > MAX_DID_CHARS) did.take(MAX_DID_CHARS) + "…" else did).append('\n')
    }
    val said = oneLine(reply)
    if (said.isNotEmpty()) {
      append("  - Said: ").append(if (said.length > MAX_SAID_CHARS) said.take(MAX_SAID_CHARS) + "…" else said).append('\n')
    }
  }

  private fun oneLine(text: String): String = text.replace(Regex("\\s+"), " ").trim()
}
