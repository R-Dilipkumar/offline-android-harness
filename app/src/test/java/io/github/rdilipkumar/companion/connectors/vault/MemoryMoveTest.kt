package io.github.rdilipkumar.companion.connectors.vault

import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MemoryMoveTest {
  private fun folder() = DirectoryVaultFiles(Files.createTempDirectory("notes").toFile())

  @Test
  fun theChosenFoldersNoteIsCopiedAndLeftWhereItWas() {
    val vault = folder().apply { writeText(MemoryNote.PATH, "- Likes tea\n") }
    val app = folder()
    MemoryMove.copy(vault, app)
    assertEquals("- Likes tea\n", app.readText(MemoryNote.PATH))
    assertEquals("- Likes tea\n", vault.readText(MemoryNote.PATH))
  }

  @Test
  fun aDifferentNoteAlreadyInTheAppFolderIsKept() {
    val vault = folder().apply { writeText(MemoryNote.PATH, "- Likes tea\n") }
    val app = folder().apply { writeText(MemoryNote.PATH, "- Likes coffee\n") }
    MemoryMove.copy(vault, app)
    assertEquals("- Likes tea\n", app.readText(MemoryNote.PATH))
    assertEquals("- Likes coffee\n", app.readText(MemoryMove.KEPT_PATH))
  }

  @Test
  fun nothingHappensWhenTheChosenFolderHasNoNote() {
    val app = folder()
    MemoryMove.copy(folder(), app)
    assertNull(app.readText(MemoryNote.PATH))
  }

  @Test
  fun chatsGoIntoOneFilePerDayWithEachReplyOnItsOwnLines() {
    val morning = LocalDateTime.of(2026, 12, 13, 9, 5)
    val first = ChatFile.entry(morning, "turn on the\nflashlight", "It's on.", listOf("phone: Turned the flashlight on."))
    val text = ChatFile.appended(ChatFile.appended(null, morning, first), morning, ChatFile.entry(morning.plusHours(1), "thanks", "", emptyList()))
    assertEquals("Chats/2026-12-13.md", ChatFile.pathFor(morning))
    assertTrue(text.startsWith("# Chats on 2026-12-13\n\n## 09:05\n**You:** turn on the flashlight\n**Rodeai:** It's on.\n*Did:* phone: Turned the flashlight on.\n"))
    assertTrue(text.endsWith("## 10:05\n**You:** thanks\n**Rodeai:** (no answer)\n"))
  }
}
