package io.github.rdilipkumar.companion.connectors.custom

import io.github.rdilipkumar.companion.agent.ToolRunner
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolResults
import io.github.rdilipkumar.companion.agent.tools.ToolSpec
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data class WorkflowStep(val tool: String, val values: Map<String, String> = emptyMap())

object Workflows {
  const val MAX_STEPS = 10
  private const val MAX_DEPTH = 3
  private const val STEP_RESULT_CHARS = 1500
  private const val RESULT_CHARS = 3000

  private val placeholder = Regex("\\{([^{}]*)\\}")
  private val stepRef = Regex("step([1-9][0-9]?)")
  private val builtInValues = setOf("today", "now")
  private val keyAt = Regex("(?:^|\\s)([a-z_][a-z0-9_]*)=")

  // `tool key=value key=value`: a value runs up to the next ` key=`, or is "quoted" when it holds one itself.
  fun parseStep(line: String): WorkflowStep {
    val text = line.trim()
    val tool = text.substringBefore(' ').trim()
    if (tool.isEmpty()) throw ToolInputException("a step is empty")
    val rest = text.substringAfter(' ', "")
    val values = linkedMapOf<String, String>()
    var at = 0
    while (at < rest.length) {
      val key = keyAt.find(rest, at) ?: break
      if (values.isEmpty() && rest.substring(0, key.range.first).isNotBlank()) break
      val start = key.range.last + 1
      if (rest.startsWith("\"", start)) {
        val close = rest.indexOf('"', start + 1)
        if (close < 0) throw ToolInputException("step \"$text\": a quote is never closed")
        values[key.groupValues[1]] = rest.substring(start + 1, close)
        at = close + 1
      } else {
        val next = keyAt.find(rest, start)
        val end = next?.range?.first ?: rest.length
        values[key.groupValues[1]] = rest.substring(start, end).trim()
        at = end
      }
    }
    if (values.isEmpty() && rest.isNotBlank()) throw ToolInputException("step \"$text\": write its values as key=value")
    return WorkflowStep(tool, values)
  }

  fun formatStep(step: WorkflowStep): String =
    (listOf(step.tool) + step.values.map { (key, value) -> "$key=${if (keyAt.containsMatchIn(" $value") || value.startsWith('"')) "\"$value\"" else value}" })
      .joinToString(" ")

  fun valuesUsed(steps: List<WorkflowStep>): List<String> =
    steps.flatMap { step -> step.values.values.flatMap { value -> placeholder.findAll(value).map { it.groupValues[1] }.toList() } }
      .filter { it !in builtInValues && !stepRef.matches(it) }
      .distinct()

  fun problems(steps: List<WorkflowStep>): List<String> = buildList {
    if (steps.isEmpty()) add("A workflow needs at least one step.")
    if (steps.size > MAX_STEPS) add("A workflow can have at most $MAX_STEPS steps.")
    steps.forEachIndexed { index, step ->
      if (step.tool.isBlank()) add("Step ${index + 1} names no tool.")
      step.values.values.flatMap { value -> placeholder.findAll(value).map { it.groupValues[1] }.toList() }
        .mapNotNull { stepRef.matchEntire(it)?.groupValues?.get(1)?.toInt() }
        .filter { it > index }
        .forEach { add("Step ${index + 1} uses {step$it}, which hasn't run yet.") }
    }
  }

  suspend fun run(workflow: CustomTool, values: Map<String, String>, runStep: suspend (ToolCall) -> String): String {
    val depth = currentCoroutineContext()[Depth]?.value ?: 0
    if (depth >= MAX_DEPTH) throw ToolFailure("Workflows call each other too deep (more than $MAX_DEPTH), so ${workflow.name} stopped.")
    val results = mutableListOf<String>()
    val lines = mutableListOf<String>()
    withContext(Depth(depth + 1)) {
      for ((index, step) in workflow.steps.withIndex()) {
        val filled = step.values.mapValues { (_, value) -> fill(value, values, results) }
        val result = runStep(ToolCall(step.tool, filled))
        val shown = ToolResults.forHistory(result).take(STEP_RESULT_CHARS)
        lines += "Step ${index + 1} ${step.tool}: $shown"
        if (ToolRunner.failed(result)) {
          throw ToolFailure("${workflow.name} stopped at step ${index + 1} (${step.tool}): ${result.removePrefix(ToolRunner.ERROR).trim()}\n${lines.dropLast(1).joinToString("\n")}".trim())
        }
        results += result
      }
    }
    return lines.joinToString("\n").take(RESULT_CHARS)
  }

  private fun fill(text: String, values: Map<String, String>, results: List<String>): String = placeholder.replace(text) { match ->
    val name = match.groupValues[1]
    when {
      name == "today" -> LocalDate.now().format(DateTimeFormatter.ISO_LOCAL_DATE)
      name == "now" -> LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
      stepRef.matches(name) -> results.getOrNull(name.removePrefix("step").toInt() - 1)?.let { ToolResults.forHistory(it).trim() }
        ?: throw ToolInputException("{$name} isn't there yet")
      else -> values[name] ?: throw ToolInputException("$name is missing")
    }
  }

  private class Depth(val value: Int) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<Depth>
  }

  val makeWorkflow = ToolSpec(
    name = "make_workflow",
    description = "Saves steps that worked as one workflow, switched off until the user checks it, so next time one call " +
      "does them all. Each step is one line: a tool name, then its values as key=value, like " +
      "\"files action=read path=Documents/{day}.md\" or \"open action=website target=https://example.com/?q={query}\". " +
      "A step can use the workflow's {values}, an earlier step's result as {step1}, and {today}.",
    params = listOf(
      ToolParam("name", ParamType.TEXT, "Small letters and _, like read_daily_note."),
      ToolParam("description", ParamType.TEXT, "One sentence on what it does."),
      ToolParam("steps", ParamType.TEXT_LIST, "The steps in order, one per line: tool key=value key=value."),
      ToolParam("app", ParamType.TEXT, "The app it's for, like Obsidian.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  val findAction = ToolSpec(
    name = "find_action",
    description = "Searches the user's saved actions and workflows, switched on or off, for one that does what's asked. " +
      "Use it first whenever none of your other tools clearly does it (setting an alarm, sending a message, an app's " +
      "notes), before guessing, asking or saying you can't.",
    params = listOf(ToolParam("words", ParamType.TEXT, "What it should do or the app, like read obsidian note.")),
    risk = Risk.READ,
  )
}
