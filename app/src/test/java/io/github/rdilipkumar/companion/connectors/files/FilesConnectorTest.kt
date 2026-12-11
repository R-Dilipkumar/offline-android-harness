package io.github.rdilipkumar.companion.connectors.files

import io.github.rdilipkumar.companion.agent.Approvals
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FilesConnectorTest {
  @get:Rule val folder = TemporaryFolder()

  private var access = true
  private val root by lazy { folder.newFolder("sdcard") }
  private val files by lazy {
    FilesConnector(Approvals(shouldAsk = { true }, answerWaitMs = 50), root, hasAccess = { access })
  }

  private val actions = mapOf("list_files" to "list", "read_file" to "read", "write_file" to "write", "delete_file" to "delete")

  /** Calls the files tool the way the old single-purpose tools were called. */
  private fun run(tool: String, vararg values: Pair<String, String>): String = runBlocking {
    val renamed = values.map { (name, value) -> (if (name == "folder") "path" else name) to value }
    files.tools.single().run(ToolArguments(renamed.toMap() + ("action" to actions.getValue(tool))))
  }

  @Test
  fun pathsStayInsideSharedStorage() {
    assertEquals(File(root, "Download/a.txt").canonicalFile, files.resolve("/sdcard/Download/a.txt"))
    assertEquals(File(root, "Download/a.txt").canonicalFile, files.resolve("/storage/emulated/0/Download/a.txt"))
    listOf("../outside.txt", "Download/../../outside.txt").forEach {
      assertThrows(it, ToolInputException::class.java) { files.resolve(it) }
    }
    listOf("Android/data/com.other.app/x", "android/OBB/game").forEach {
      assertThrows(it, ToolFailure::class.java) { files.resolve(it) }
    }
  }

  @Test
  fun writesAddsReadsListsAndDeletes() {
    assertEquals("Wrote Documents/todo.txt.", run("write_file", "path" to "Documents/todo.txt", "text" to "buy milk"))
    assertEquals("Added to Documents/todo.txt.", run("write_file", "path" to "Documents/todo.txt", "text" to "buy eggs", "mode" to "add_to_end"))
    assertEquals("buy milk\nbuy eggs", run("read_file", "path" to "Documents/todo.txt"))
    assertTrue(run("list_files", "folder" to "Documents").contains("todo.txt"))
    assertTrue(run("list_files").contains("Documents/"))
    assertEquals("Deleted Documents/todo.txt.", run("delete_file", "path" to "Documents/todo.txt"))
    assertFalse(File(root, "Documents/todo.txt").exists())
  }

  @Test
  fun replacingTextAsksFirst() {
    run("write_file", "path" to "a.txt", "text" to "old")
    // Nobody answers within the wait, which counts as no.
    assertThrows(ToolFailure::class.java) { run("write_file", "path" to "a.txt", "text" to "new") }
    assertEquals("old", File(root, "a.txt").readText())
  }

  @Test
  fun refusesWhatWouldLoseOrHideData() {
    File(root, "Pictures").mkdirs()
    File(root, "Pictures/cat.jpg").writeBytes(byteArrayOf(1, 0, 2))
    assertThrows(ToolFailure::class.java) { run("delete_file", "path" to "Pictures") }
    assertThrows(ToolFailure::class.java) { run("read_file", "path" to "Pictures/cat.jpg") }
    assertThrows(ToolFailure::class.java) { run("delete_file", "path" to "/sdcard") }
    assertThrows(ToolInputException::class.java) { run("delete_file", "path" to "") }
    assertThrows(ToolFailure::class.java) { run("read_file", "path" to "missing.txt") }
    assertThrows(ToolInputException::class.java) { run("write_file", "path" to "b.txt", "text" to "x", "mode" to "overwrite_all") }
  }

  @Test
  fun saysWhenAllFilesAccessIsMissing() {
    access = false
    val error = assertThrows(ToolFailure::class.java) { run("list_files") }
    assertTrue(error.message!!.contains("All files access"))
  }

  @Test
  fun readsOnlyTheStartOfLongFiles() {
    File(root, "long.txt").writeText("x".repeat(10_000))
    val text = run("read_file", "path" to "long.txt")
    assertTrue(text.endsWith("(The file is longer: this is its start.)"))
  }
}
