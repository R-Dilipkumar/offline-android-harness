package io.github.rdilipkumar.companion.connectors.vault

import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VaultConnectorTest {
  @get:Rule
  val folder = TemporaryFolder()

  private val clock = Clock.fixed(Instant.parse("2026-12-06T05:05:00Z"), ZoneId.of("Asia/Kolkata"))
  private val noSearch = object : VaultSearch {
    override suspend fun search(vault: VaultFiles, query: String, limit: Int): List<SearchHit> = emptyList()
  }

  private fun vault() = DirectoryVaultFiles(folder.root)

  private fun connector(vault: VaultFiles? = vault()) = VaultConnector({ vault }, noSearch, clock)

  private val merged = mapOf(
    "save_fact" to ("memory" to "save"), "forget_fact" to ("memory" to "forget"),
    "memory_search" to ("search_notes" to null),
  )

  /** Calls the merged tools the way the old single-purpose tools were called. */
  private fun run(connector: VaultConnector, tool: String, vararg arguments: Pair<String, Any?>): String = runBlocking {
    val (name, action) = merged.getValue(tool)
    val values = arguments.map { (key, value) ->
      when {
        key == "item" -> "items" to listOf(value)
        key == "about" -> "fact" to value
        else -> key to value
      }
    }.toMap() + (if (action != null) mapOf("action" to action) else emptyMap())
    connector.tools.single { it.spec.name == name }.run(ToolArguments(values))
  }

  @Test
  fun factsGoIntoTheMemoryNoteAndTheInstructions() = runBlocking {
    var changes = 0
    val vault = vault()
    val connector = VaultConnector({ vault }, noSearch, clock, memoryChanged = { changes++ })
    assertEquals(VaultTools.GUIDE, connector.promptAddition())
    assertEquals(null, connector.memoryNote())
    assertEquals(
      "Saved: Their sister's birthday is on March 3",
      run(connector, "save_fact", "fact" to "Their sister's birthday is on March 3", "section" to "Dates"),
    )
    assertEquals("That was already saved.", run(connector, "save_fact", "fact" to "their sister's birthday is on march 3"))
    assertEquals(
      "Saved: Their sister's birthday is on March 4 (it replaced: Their sister's birthday is on March 3 (2026-12-06))",
      run(connector, "save_fact", "fact" to "Their sister's birthday is on March 4"),
    )
    assertEquals(2, changes)
    assertEquals(
      "What you remember about the user (from their memory note):\nDates:\n- Their sister's birthday is on March 4 (2026-12-06)",
      connector.memoryNote(),
    )
    assertEquals("Forgot: Their sister's birthday is on March 4 (2026-12-06)", run(connector, "forget_fact", "about" to "sister's birthday"))
    assertEquals(null, connector.memoryNote())
    assertEquals(3, changes)
  }

  @Test
  fun oldFactsMoveIntoTheMemoryNote() = runBlocking {
    File(folder.root, "Harness").mkdirs()
    File(folder.root, "Harness/Core.md").writeText("# What I know about you\n\n- Likes tea (2026-12-01)\n")
    assertEquals("What you remember about the user (from their memory note):\nOther:\n- Likes tea (2026-12-01)", connector().memoryNote())
    assertTrue(File(folder.root, "Harness/Memory.md").isFile)
  }

  @Test
  fun withoutAFolderTheToolsSayHowToFixIt() = runBlocking {
    val connector = connector(vault = null)
    val failure = assertThrows(ToolFailure::class.java) { run(connector, "save_fact", "fact" to "Likes tea") }
    assertTrue(failure.message!!.contains("Settings"))
  }

  @Test
  fun hiddenFoldersAreNotListed() {
    File(folder.root, ".obsidian").mkdirs()
    File(folder.root, ".obsidian/workspace.md").writeText("x")
    File(folder.root, "Daily.md").writeText("y")
    assertEquals(listOf("Daily.md"), vault().listMarkdown().map { it.path })
  }

  @Test
  fun chunksFollowHeadingsAndStaySmall() {
    val long = "word ".repeat(300).trim()
    val chunks = MarkdownChunker.chunks("# Car\n\nOil change.\n\nTyres.\n\n## Bike\n\n$long")
    assertEquals(Chunk("Car", "Oil change.\n\nTyres."), chunks.first())
    assertTrue(chunks.drop(1).all { it.heading == "Bike" && it.text.length <= MarkdownChunker.MAX_CHUNK_CHARS })
    assertEquals(long.replace(" ", ""), chunks.drop(1).joinToString("") { it.text }.replace(Regex("\\s"), ""))
  }

  @Test
  fun searchWordsDropFillerWords() {
    assertEquals(listOf("car", "service"), SearchWords.of("What did I write about the car service?"))
    assertEquals("\"car\"* OR \"service\"*", SearchWords.ftsQuery("the car service"))
    assertNull(SearchWords.ftsQuery("what is it?"))
  }

  @Test
  fun aNoteChangedMeanwhileIsNotOverwritten() {
    val vault = vault()
    vault.writeText("Lists/Groceries.md", "- [ ] milk\n")
    assertThrows(java.io.IOException::class.java) { vault.replaceText("Lists/Groceries.md", "- [ ] tea\n", "- [ ] tea\n- [ ] eggs\n") }
    assertEquals("- [ ] milk\n", vault.readText("Lists/Groceries.md"))
    vault.replaceText("Lists/Groceries.md", "- [ ] milk\n", "- [ ] milk\n- [ ] eggs\n")
    assertEquals("- [ ] milk\n- [ ] eggs\n", vault.readText("Lists/Groceries.md"))
    assertTrue(folder.root.walkTopDown().none { it.name.endsWith(".part") })
  }


  @Test
  fun memoryChangesAreLoggedAsTheLinesRemovedAndAdded() = runBlocking {
    val logged = mutableListOf<List<String>>()
    val connector = VaultConnector({ vault() }, noSearch, clock, changes = { name, target, before, after -> logged += listOf(name, target, before, after) })
    run(connector, "save_fact", "fact" to "Likes tea")
    assertEquals("memory", logged[0][0])
    assertEquals("(nothing removed)", logged[0][2])
    assertTrue(logged[0][3], "Likes tea" in logged[0][3])
  }

  @Test
  fun lineChangesNameANewFile() {
    assertEquals("(new file)" to "- a", VaultConnector.lineChanges(null, "- a\n"))
    assertEquals("- a" to "- b", VaultConnector.lineChanges("- a\n", "- b\n"))
  }
}
