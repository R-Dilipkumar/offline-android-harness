package io.github.rdilipkumar.companion.connectors.vault

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Each finished reply, kept as plain text so the notes tool can find earlier chats. One file per day. */
object ChatFile {
  fun pathFor(time: LocalDateTime): String = "Chats/${time.format(DateTimeFormatter.ISO_LOCAL_DATE)}.md"

  fun entry(time: LocalDateTime, request: String, reply: String, actions: List<String>): String = buildString {
    append("## ").append(time.format(DateTimeFormatter.ofPattern("HH:mm"))).append('\n')
    append("**You:** ").append(oneParagraph(request)).append('\n')
    append("**Rodeai:** ").append(oneParagraph(reply).ifEmpty { "(no answer)" }).append('\n')
    if (actions.isNotEmpty()) append("*Did:* ").append(actions.joinToString("; ") { oneParagraph(it) }).append('\n')
  }

  fun appended(existing: String?, time: LocalDateTime, entry: String): String =
    (existing ?: "# Chats on ${time.format(DateTimeFormatter.ISO_LOCAL_DATE)}\n").trimEnd() + "\n\n" + entry

  private fun oneParagraph(text: String): String = text.replace(Regex("\\s*\\n\\s*"), " ").trim()
}
