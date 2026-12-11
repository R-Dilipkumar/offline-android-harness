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
    val again = ActionLog(file)
    assertEquals(2, again.entries.value.size)
    assertEquals("0", again.entries.value.first().before)
  }
}
