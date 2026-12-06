package io.github.rdilipkumar.companion.agent

import io.github.rdilipkumar.companion.agent.tools.GemmaToolFormat
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolCallFormatException
import io.github.rdilipkumar.companion.connectors.apps.AppsTools
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class AgentToolChoiceEval {
  private val serverUrl: String? = System.getenv("AGENT_EVAL_URL")
  private val modelLabel = System.getenv("AGENT_EVAL_LABEL") ?: "model"

  private class Expect(val tool: String, val what: String, val check: (Map<String, Any?>) -> Boolean)

  private class Case(val request: String, val accepts: List<Expect>)

  private fun text(arguments: Map<String, Any?>, name: String): String = arguments[name]?.toString()?.lowercase() ?: ""

  private fun number(arguments: Map<String, Any?>, name: String): Long? = when (val value = arguments[name]) {
    is Long -> value
    is Double -> value.toLong()
    is String -> value.trim().toLongOrNull()
    else -> null
  }

  private fun app(name: String) = Expect("open_app", "open_app($name)") { name in text(it, "name") }
  private fun timer(seconds: Long, label: String? = null) =
    Expect("set_timer", "set_timer($seconds${label?.let { ", $it" } ?: ""})") {
      number(it, "seconds") == seconds && (label == null || label in text(it, "label"))
    }
  private fun alarm(hour: Long, minute: Long, label: String? = null) =
    Expect("set_alarm", "set_alarm($hour:$minute${label?.let { ", $it" } ?: ""})") {
      number(it, "hour") == hour && number(it, "minute") == minute && (label == null || label in text(it, "label"))
    }
  private fun search(word: String, browser: String? = null) =
    Expect("web_search", "web_search(~$word${browser?.let { " in $it" } ?: ""})") {
      word in text(it, "query") && (browser == null || browser in text(it, "app"))
    }
  private fun settings(page: String) = Expect("open_settings", "open_settings($page)") { text(it, "page") == page }

  private val cases = listOf(
    Case("open chrome", listOf(app("chrome"))),
    Case("launch youtube", listOf(app("youtube"))),
    Case("can you open the camera", listOf(app("camera"))),
    Case("start gmail please", listOf(app("gmail"))),
    Case("open my photos", listOf(app("photos"))),
    Case("open the calculator app", listOf(app("calculator"))),
    Case("open whatsapp", listOf(app("whatsapp"))),
    Case("set a timer for 5 minutes", listOf(timer(300))),
    Case("timer for 10 minutes for the pasta", listOf(timer(600))),
    Case("start a one hour timer", listOf(timer(3600))),
    Case("set a 25 minute timer called focus", listOf(timer(1500, "focus"))),
    Case("countdown 2 minutes 30 seconds", listOf(timer(150))),
    Case("remind me in 90 seconds", listOf(timer(90))),
    Case("wake me up at 6:30 am", listOf(alarm(6, 30))),
    Case("set an alarm for 7 pm", listOf(alarm(19, 0))),
    Case("alarm at 5:45 called gym", listOf(alarm(5, 45, "gym"))),
    Case("set an alarm for 22:15", listOf(alarm(22, 15))),
    Case("search the web for today's weather", listOf(search("weather"))),
    Case("google how tall mount everest is", listOf(search("everest"))),
    Case("look up cheap flights to Chennai in Chrome", listOf(search("flight", "chrome"))),
    Case("find the latest cricket score online", listOf(search("cricket"))),
    Case("open wifi settings", listOf(settings("wifi"))),
    Case("take me to bluetooth settings", listOf(settings("bluetooth"))),
    Case("I want to change my screen brightness", listOf(settings("display"))),
    Case("show me my battery usage", listOf(settings("battery"))),
    Case("open developer options", listOf(settings("developer_options"))),
    Case("open location settings", listOf(settings("location"))),
    Case("change the phone's language", listOf(settings("language"))),
    Case("open settings", listOf(settings("main"), app("settings"))),
    Case("open chrome and search for weather", listOf(search("weather", "chrome"), app("chrome"))),
    Case("hi, how are you?", emptyList()),
    Case("tell me a joke", emptyList()),
    Case("what's 12 times 8?", emptyList()),
    Case("thanks, that's all", emptyList()),
    Case("what's your name?", emptyList()),
    Case("I had a rough day at work", emptyList()),
    Case("what is the capital of France?", emptyList()),
    Case("how do I set a timer on an iPhone?", emptyList()),
    Case("do you like music?", emptyList()),
    Case("what can you do?", emptyList()),
  )

  @Test
  fun picksTheRightTool() {
    assumeTrue("Set AGENT_EVAL_URL to a running llama-server to run this", serverUrl != null)
    val rows = mutableListOf<String>()
    var right = 0
    var unreadable = 0
    var talkedFirst = 0
    val startMs = System.currentTimeMillis()
    for (case in cases) {
      val prompt = GemmaPrompt.build(AgentPrompts.system(withTools = true), listOf(GemmaPrompt.Turn(GemmaPrompt.Role.USER, case.request)), AppsTools.all)
      val (content, stoppedAtCallEnd) = complete(prompt.removePrefix("<bos>"))
      val reader = ReplyReader()
      reader.add(content + if (stoppedAtCallEnd) GemmaToolFormat.CALL_END else "")
      val before = reader.visibleText().trim()
      val callText = reader.callText()
      var call: ToolCall? = null
      var problem: String? = null
      if (reader.callStarted && callText == null) problem = "call not finished"
      if (callText != null) {
        try {
          call = GemmaToolFormat.parseCall(callText)
        } catch (e: ToolCallFormatException) {
          problem = e.message
          unreadable++
        }
        if (before.isNotEmpty()) talkedFirst++
      }
      val ok = problem == null && if (case.accepts.isEmpty()) call == null else call != null && case.accepts.any { it.tool == call.name && it.check(call.arguments) }
      if (ok) right++
      val expected = if (case.accepts.isEmpty()) "no tool" else case.accepts.joinToString(" or ") { it.what }
      val got = problem ?: call?.let { "${it.name}${it.arguments}" } ?: "reply: ${before.take(60)}"
      rows += "| ${if (ok) "yes" else "**no**"} | ${case.request} | $expected | ${got.replace("|", "/")} | ${before.take(50).replace("|", "/")} |"
    }
    val seconds = (System.currentTimeMillis() - startMs) / 1000
    val score = right * 100 / cases.size
    val report = buildString {
      appendLine("# Tool choice test: $modelLabel, ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}")
      appendLine()
      appendLine("Right: $right of ${cases.size} ($score%). Unreadable calls: $unreadable. Calls with text before them: $talkedFirst. Took $seconds s on the PC (llama-server, temperature 0).")
      appendLine()
      appendLine("| Right | Request | Expected | Got | Text before the call |")
      appendLine("|---|---|---|---|---|")
      rows.forEach { appendLine(it) }
    }
    val resultsDir = File("..", "bench/results").canonicalFile.apply { mkdirs() }
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    File(resultsDir, "agent-eval-$modelLabel-$stamp.md").writeText(report)
    println(report)
    assertTrue("Only $score% right, below 90%", score >= 90)
  }

  private fun complete(prompt: String): Pair<String, Boolean> {
    val body = buildJsonObject {
      put("prompt", prompt)
      put("n_predict", 160)
      put("temperature", 0)
      put("cache_prompt", true)
      put("stop", buildJsonArray { add(JsonPrimitive(GemmaToolFormat.CALL_END)); add(JsonPrimitive("<turn|>")) })
    }.toString()
    val connection = URI("$serverUrl/completion").toURL().openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.doOutput = true
    connection.connectTimeout = 10_000
    connection.readTimeout = 600_000
    connection.setRequestProperty("Content-Type", "application/json")
    connection.outputStream.use { it.write(body.toByteArray()) }
    check(connection.responseCode == 200) { "llama-server answered ${connection.responseCode}" }
    val answer = Json.parseToJsonElement(connection.inputStream.bufferedReader().readText()).jsonObject
    val stoppingWord = answer["stopping_word"]?.jsonPrimitive?.content
    return answer.getValue("content").jsonPrimitive.content to (stoppingWord == GemmaToolFormat.CALL_END)
  }
}
