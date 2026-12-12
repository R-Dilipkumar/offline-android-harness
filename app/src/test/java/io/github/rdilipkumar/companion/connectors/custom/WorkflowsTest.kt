package io.github.rdilipkumar.companion.connectors.custom

import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.time.LocalDate
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowsTest {
  @Test
  fun aStepLineKeepsSpacesInsideValues() {
    val step = Workflows.parseStep("files action=write path=Notes/{day}.md text=buy milk and eggs")
    assertEquals("files", step.tool)
    assertEquals(mapOf("action" to "write", "path" to "Notes/{day}.md", "text" to "buy milk and eggs"), step.values)
    assertEquals(step, Workflows.parseStep(Workflows.formatStep(step)))
    assertEquals(WorkflowStep("date_time"), Workflows.parseStep("date_time"))
    assertThrows(ToolInputException::class.java) { Workflows.parseStep("files read the note") }
  }

  @Test
  fun valuesAreEverythingButStepResultsAndTheDate() {
    val steps = listOf(
      Workflows.parseStep("files action=read path=Notes/{day}.md"),
      Workflows.parseStep("open action=website target=https://example.com/?q={step1} on {today} by {who}"),
    )
    assertEquals(listOf("day", "who"), Workflows.valuesUsed(steps))
    assertEquals(emptyList<String>(), Workflows.problems(steps))
    assertTrue(Workflows.problems(listOf(Workflows.parseStep("files action=read path={step2}"))).single().contains("hasn't run yet"))
    assertTrue(Workflows.problems(emptyList()).isNotEmpty())
  }

  @Test
  fun stepsRunInOrderAndPassResultsOn() = runBlocking {
    val calls = mutableListOf<ToolCall>()
    val workflow = CustomTool(
      "read_and_open", "Reads then opens.", CustomAction.WORKFLOW,
      params = listOf(CustomParam("day", "The day.")),
      steps = listOf(
        Workflows.parseStep("files action=read path=Notes/{day}.md"),
        Workflows.parseStep("open action=website target={step1} {today}"),
      ),
    )
    val result = Workflows.run(workflow, mapOf("day" to "2026-12-09")) { call ->
      calls += call
      if (call.name == "files") "example.com" else "Opened."
    }
    assertEquals("Notes/2026-12-09.md", calls[0].arguments["path"])
    assertEquals("example.com ${LocalDate.now()}", calls[1].arguments["target"])
    assertEquals("Step 1 files: example.com\nStep 2 open: Opened.", result)
  }

  @Test
  fun aFailedStepStopsTheRest() {
    val workflow = CustomTool(
      "two", "Two steps.", CustomAction.WORKFLOW,
      steps = listOf(Workflows.parseStep("files action=list"), Workflows.parseStep("date_time")),
    )
    var calls = 0
    val failure = assertThrows(ToolFailure::class.java) {
      runBlocking {
        Workflows.run(workflow, emptyMap()) {
          calls++
          "Error: no access"
        }
      }
    }
    assertEquals(1, calls)
    assertTrue(failure.message!!, "stopped at step 1 (files): no access" in failure.message!!)
  }

  @Test
  fun aWorkflowCallingItselfStops() {
    val workflow = CustomTool("loop", "Calls itself.", CustomAction.WORKFLOW, steps = listOf(WorkflowStep("loop")))
    lateinit var runStep: suspend (ToolCall) -> String
    runStep = { _ ->
      try {
        Workflows.run(workflow, emptyMap(), runStep)
      } catch (e: ToolFailure) {
        "Error: ${e.message}"
      }
    }
    val failure = assertThrows(ToolFailure::class.java) { runBlocking { Workflows.run(workflow, emptyMap(), runStep) } }
    assertTrue(failure.message!!, "too deep" in failure.message!!)
  }

  @Test
  fun actionsAreGroupedByTheAppTheyReach() {
    fun app(kind: CustomAction, template: String, app: String = "") = CustomTools.appOf(CustomTool("a_b", "x", kind, template, app = app))
    assertEquals("com.google.android.keep", app(CustomAction.INTENT, "intent:#Intent;action=x;package=com.google.android.keep;end"))
    assertEquals("youtube.com", app(CustomAction.LINK, "https://www.youtube.com/results?search_query={q}"))
    assertEquals("smsto", app(CustomAction.LINK, "smsto:{number}"))
    assertEquals("Phone (shell)", app(CustomAction.SHELL, "settings get global {k}"))
    assertEquals("Obsidian", app(CustomAction.WORKFLOW, "", app = "Obsidian"))
  }

  @Test
  fun aWorkflowNeedsValidStepsToBeSaved() {
    val good = CustomTool(
      "read_note", "Reads a note.", CustomAction.WORKFLOW,
      params = listOf(CustomParam("day", "The day.")),
      steps = listOf(Workflows.parseStep("files action=read path=Notes/{day}.md")),
    )
    assertEquals(emptyList<String>(), CustomTools.problems(good, setOf("files")))
    assertTrue(CustomTools.problems(good.copy(steps = emptyList()), emptySet()).any { "at least one step" in it })
    assertTrue(CustomTools.problems(good.copy(params = emptyList()), emptySet()).any { "no value called day" in it })
  }

  @Test
  fun aQuotedValueCanHoldKeyLikeText() {
    val step = Workflows.parseStep("files action=write path=a.txt text=\"width=100 height=50\"")
    assertEquals(mapOf("action" to "write", "path" to "a.txt", "text" to "width=100 height=50"), step.values)
    assertEquals(step, Workflows.parseStep(Workflows.formatStep(step)))
    assertThrows(ToolInputException::class.java) { Workflows.parseStep("files text=\"open") }
  }
}
