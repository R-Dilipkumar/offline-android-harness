package io.github.rdilipkumar.companion.agent

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Test

class ActionLogTest {
  @Test
  fun keepsEntriesAcrossRestarts() {
    val file = File(Files.createTempDirectory("log").toFile(), "log.jsonl")
    val log = ActionLog(file)
    log.add(LogEntry(1, LogKind.SETTING, "Shizuku", "zen_mode", "settings put global zen_mode 1", "Done.", true, "global", "zen_mode", "0", "1"))
    log.add(LogEntry(2, LogKind.TOOL, "chat", "phone_status", "", "Battery 80%", false))
    log.flush()
    val again = ActionLog(file)
    assertEquals(2, again.entries.value.size)
    assertEquals("0", again.entries.value.first().before)
  }

  @Test
  fun changesMadeInsideAToolCallPointBackToIt() = kotlinx.coroutines.runBlocking {
    val log = ActionLog(File(Files.createTempDirectory("log").toFile(), "log.jsonl"))
    kotlinx.coroutines.withContext(LogPlace("chat 1", 10L, 20L, "chat")) { log.change("files", "Download/a.txt", "no file", "5 bytes: hello") }
    val entry = log.entries.value.single()
    assertEquals(LogKind.CHANGE, entry.kind)
    assertEquals(20L, entry.parentId)
    assertEquals(10L, entry.requestId)
    assertEquals("chat 1", entry.chatId)
    assertEquals("chat", entry.source)
    val text = ActionLog.asText(log.entries.value)
    org.junit.Assert.assertTrue(text, "before: no file" in text && "after: 5 bytes: hello" in text)
  }

  @Test
  fun clearingEmptiesTheLogForGood() {
    val file = File(Files.createTempDirectory("log").toFile(), "log.jsonl")
    val log = ActionLog(file)
    log.add(LogEntry(2, LogKind.TOOL, "chat", "phone_status", "", "Battery 80%", false))
    log.clear()
    log.flush()
    assertEquals(0, log.entries.value.size)
    assertEquals(0, ActionLog(file).entries.value.size)
  }
}
