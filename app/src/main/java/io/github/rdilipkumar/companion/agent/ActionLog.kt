package io.github.rdilipkumar.companion.agent

import android.util.Log
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

enum class LogKind {
  /** A tool the model or the user ran. */
  TOOL,

  /** A shell command that ran through Shizuku and may have changed something. */
  COMMAND,

  /** One Android setting changed, with its value before and after. */
  SETTING,
}

@Serializable
data class LogEntry(
  val timeMs: Long,
  val kind: LogKind,
  /** Who started it: chat, try, put back, test. */
  val source: String,
  val name: String,
  val detail: String,
  val result: String,
  /** True when it could have changed something on the phone. */
  val changes: Boolean,
  val namespace: String? = null,
  val key: String? = null,
  val before: String? = null,
  val after: String? = null,
)

/**
 * Every tool call, every changing shell command and every setting change the app makes, kept on the phone
 * in one file (newest last) so the user can see what changed what, and put a setting back.
 */
class ActionLog(private val file: File) {
  private val json = Json { ignoreUnknownKeys = true }
  private val lock = Any()
  private var linesInFile = if (file.isFile) file.useLines { lines -> lines.count { it.isNotBlank() } } else 0
  private val _entries = MutableStateFlow(load())
  val entries: StateFlow<List<LogEntry>> = _entries.asStateFlow()

  fun add(entry: LogEntry): Unit = synchronized(lock) {
    val kept = (_entries.value + entry).takeLast(MAX_ENTRIES)
    _entries.value = kept
    try {
      linesInFile++
      if (linesInFile > MAX_ENTRIES + TRIM_SLACK) {
        file.writeText(kept.joinToString("\n", postfix = "\n") { json.encodeToString(LogEntry.serializer(), it) })
        linesInFile = kept.size
      } else {
        file.appendText(json.encodeToString(LogEntry.serializer(), entry) + "\n")
      }
    } catch (e: IOException) {
      Log.e(TAG, "The action log couldn't be written", e)
    }
  }

  private fun load(): List<LogEntry> = try {
    if (!file.isFile) {
      emptyList()
    } else {
      file.readLines().filter { it.isNotBlank() }.mapNotNull { line ->
        try {
          json.decodeFromString(LogEntry.serializer(), line)
        } catch (e: SerializationException) {
          Log.w(TAG, "Skipped an unreadable action log line", e)
          null
        } catch (e: IllegalArgumentException) {
          Log.w(TAG, "Skipped an unreadable action log line", e)
          null
        }
      }.takeLast(MAX_ENTRIES)
    }
  } catch (e: IOException) {
    Log.e(TAG, "The action log couldn't be read", e)
    emptyList()
  }

  private companion object {
    const val TAG = "Companion"
    const val MAX_ENTRIES = 2000
    const val TRIM_SLACK = 200
  }
}
