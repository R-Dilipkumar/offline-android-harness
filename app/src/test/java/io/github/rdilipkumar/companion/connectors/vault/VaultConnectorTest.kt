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

  private fun connector(vault: VaultFiles? = vault()) = VaultConnector({ vault }, noSearch, clock, keepDiary = { true })

  private val merged = mapOf(
    "list_add" to ("list" to "add"), "list_read" to ("list" to "read"), "list_check" to ("list" to "tick"),
    "note_write" to ("note" to "write"), "note_read" to ("note" to "read"),
    "save_fact" to ("memory" to "save"), "forget_fact" to ("memory" to "forget"),
    "log_read" to ("read_diary" to null), "memory_search" to ("search_notes" to null),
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
  fun addingToAListWritesCheckboxes() {
    val connector = connector()
    assertEquals("Added Milk and Eggs to Groceries.", run(connector, "list_add", "list" to "groceries", "items" to listOf("milk", "eggs")))
    assertEquals("# Groceries\n\n- [ ] Milk\n- [ ] Eggs\n", File(folder.root, "Lists/Groceries.md").readText())
    assertEquals("Added Bread to Groceries.", run(connector, "list_add", "list" to "Groceries", "items" to listOf("Eggs", "bread")))
    assertEquals("All of that was already on Groceries.", run(connector, "list_add", "list" to "groceries", "items" to listOf("milk")))
  }

  @Test
  fun anExistingListIsFoundWhateverItsCase() {
    File(folder.root, "Lists").mkdirs()
    File(folder.root, "Lists/shopping.md").writeText("- [ ] Soap\n- [x] Rice\n")
    val connector = connector()
    assertEquals("shopping has 1 left: Soap.", run(connector, "list_read", "list" to "Shopping"))
    run(connector, "list_add", "list" to "SHOPPING", "items" to "rice, salt")
    assertEquals("- [ ] Soap\n- [x] Rice\n- [ ] Rice\n- [ ] Salt\n", File(folder.root, "Lists/shopping.md").readText())
  }

  @Test
  fun tickingOffMarksTheItemDone() {
    val connector = connector()
    run(connector, "list_add", "list" to "groceries", "items" to listOf("green chillies", "capsicum"))
    assertEquals("Ticked off Capsicum on Groceries.", run(connector, "list_check", "list" to "groceries", "item" to "capsicum"))
    assertEquals("Groceries has 1 left: Green chillies.", run(connector, "list_read", "list" to "groceries"))
    assertThrows(ToolInputException::class.java) { run(connector, "list_check", "list" to "groceries", "item" to "onions") }
    assertThrows(ToolFailure::class.java) { run(connector, "list_check", "list" to "todo", "item" to "x") }
  }

  @Test
  fun listNamesAreMatchedLoosely() {
    val connector = connector()
    run(connector, "list_add", "list" to "groceries", "items" to listOf("milk"))
    assertEquals("Groceries has 1 left: Milk.", run(connector, "list_read", "list" to "Grocery List"))
    assertEquals("Added Rice to Groceries.", run(connector, "list_add", "list" to "my grocery list", "items" to listOf("rice")))
    assertEquals("Added Call the plumber to To-do.", run(connector, "list_add", "list" to "to-do list", "items" to listOf("call the plumber")))
    assertEquals("To-do has 1 left: Call the plumber.", run(connector, "list_read", "list" to "todo"))
    assertEquals(listOf("Lists/Groceries.md", "Lists/To-do.md"), vault().listMarkdown("Lists").map { it.path }.sorted())
  }

  @Test
  fun missingListSaysSoAndNamesTheOthers() {
    val connector = connector()
    run(connector, "list_add", "list" to "groceries", "items" to listOf("milk"))
    assertEquals("There's no list called Todo yet. The lists are: Groceries.", run(connector, "list_read", "list" to "todo"))
  }

  @Test
  fun factsGoIntoTheMemoryNoteAndTheInstructions() = runBlocking {
    var changes = 0
    val vault = vault()
    val connector = VaultConnector({ vault }, noSearch, clock, memoryChanged = { changes++ }, keepDiary = { true })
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
  fun everyReplyGoesIntoTodaysDiary() = runBlocking {
    val connector = connector()
    connector.onReplyFinished("add milk to groceries", "Done, it's on the list.", listOf("Added Milk to Groceries."))
    connector.onReplyFinished("thanks", "Any time!", emptyList())
    val diary = File(folder.root, "Harness/Logs/2026-12-06.md").readText()
    assertEquals(
      "# 2026-12-06\n\n" +
        "- 10:35 **You:** add milk to groceries\n  - Did: Added Milk to Groceries.\n  - Said: Done, it's on the list.\n" +
        "- 10:35 **You:** thanks\n  - Said: Any time!\n",
      diary,
    )
    val today = run(connector, "log_read", "days_ago" to 0L)
    assertTrue(today, today.startsWith("Diary for Sunday 2026-12-06:\n- 10:35 **You:** add milk to groceries"))
    assertEquals("Nothing was written in the diary on Saturday 2026-12-05.", run(connector, "log_read", "days_ago" to 1L))
  }

  @Test
  fun notesAreCreatedThenAddedTo() {
    val connector = connector()
    assertEquals("Saved a note called Car service.", run(connector, "note_write", "title" to "car service", "text" to "Oil change at 20,000 km."))
    assertEquals("Added to the note called Car service.", run(connector, "note_write", "title" to "Car service", "text" to "Tyres next time."))
    assertEquals("Saved a note called The spare key is under.", run(connector, "note_write", "text" to "The spare key is under the blue pot."))
    assertEquals("# Car service\n\nOil change at 20,000 km.\n\nTyres next time.\n", File(folder.root, "Harness/Notes/Car service.md").readText())
  }

  @Test
  fun withoutAFolderTheToolsSayHowToFixIt() = runBlocking {
    val connector = connector(vault = null)
    val failure = assertThrows(ToolFailure::class.java) { run(connector, "list_read", "list" to "groceries") }
    assertTrue(failure.message!!.contains("Settings"))
    connector.onReplyFinished("hi", "hello", emptyList())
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
  fun changesAreLoggedAsTheLinesRemovedAndAdded() = runBlocking {
    val logged = mutableListOf<List<String>>()
    val connector = VaultConnector({ vault() }, noSearch, clock, changes = { name, target, before, after -> logged += listOf(name, target, before, after) })
    run(connector, "list_add", "list" to "groceries", "items" to listOf("milk"))
    run(connector, "list_check", "list" to "groceries", "item" to "milk")
    assertEquals("list", logged[0][0])
    assertEquals("(new file)", logged[0][2])
    assertTrue(logged[0][3], "- [ ] Milk" in logged[0][3])
    assertEquals("- [ ] Milk", logged[1][2])
    assertEquals("- [x] Milk", logged[1][3])
  }

  @Test
  fun noDiaryUnlessItsSwitchedOn() = runBlocking {
    val vault = vault()
    VaultConnector({ vault }, noSearch, clock).onReplyFinished("hi", "hello", emptyList())
    assertTrue(vault.listMarkdown().isEmpty())
  }
}
