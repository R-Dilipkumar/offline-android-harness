package io.github.rdilipkumar.companion.agent

import io.github.rdilipkumar.companion.agent.tools.GemmaToolFormat
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolCallFormatException
import io.github.rdilipkumar.companion.agent.tools.ToolSpec
import io.github.rdilipkumar.companion.connectors.apps.AppsTools
import io.github.rdilipkumar.companion.connectors.apps.MessagesTools
import io.github.rdilipkumar.companion.connectors.custom.CustomTools
import io.github.rdilipkumar.companion.connectors.files.FileTools
import io.github.rdilipkumar.companion.connectors.phone.PhoneTools
import io.github.rdilipkumar.companion.connectors.screen.ScreenTools
import io.github.rdilipkumar.companion.connectors.shell.ShellTools
import io.github.rdilipkumar.companion.connectors.vault.VaultTools
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

class AgentToolChoiceEval {
  private val serverUrl: String? = System.getenv("AGENT_EVAL_URL")
  private val modelLabel = System.getenv("AGENT_EVAL_LABEL") ?: "model"
  private val shellOn = System.getenv("AGENT_EVAL_SHELL") == "1"

  private class Expect(val tool: String, val what: String, val check: (Map<String, Any?>) -> Boolean)

  private class Case(val request: String, val accepts: List<Expect>)

  private fun text(arguments: Map<String, Any?>, name: String): String = arguments[name]?.toString()?.lowercase() ?: ""

  private fun number(arguments: Map<String, Any?>, name: String): Long? = when (val value = arguments[name]) {
    is Long -> value
    is Double -> value.toLong()
    is String -> value.trim().toLongOrNull()
    else -> null
  }

  private fun action(arguments: Map<String, Any?>) = text(arguments, "action")
  private fun app(name: String) = Expect("open_app", "open_app($name)") { name in text(it, "name") }
  private fun timer(seconds: Long, label: String? = null) =
    Expect("clock", "clock(timer $seconds${label?.let { ", $it" } ?: ""})") {
      action(it) == "timer" && number(it, "seconds") == seconds && (label == null || label in text(it, "label"))
    }
  private fun alarm(hour: Long, minute: Long, label: String? = null) =
    Expect("clock", "clock(alarm $hour:$minute${label?.let { ", $it" } ?: ""})") {
      action(it) == "alarm" && number(it, "hour") == hour && (number(it, "minute") ?: 0L) == minute && (label == null || label in text(it, "label"))
    }
  private fun search(word: String, browser: String? = null) =
    Expect("open", "open(search ~$word${browser?.let { " in $it" } ?: ""})") {
      action(it) == "search" && word in text(it, "target") && (browser == null || browser in text(it, "browser"))
    }
  private fun settings(page: String) = Expect("open", "open(settings $page)") {
    val target = text(it, "target").replace(' ', '_').removeSuffix("settings").trim('_')
    action(it) == "settings" && target.ifEmpty { "main" } == page
  }
  private fun listAdd(list: String, vararg items: String) = Expect("list", "list(add $list: ${items.joinToString()})") { arguments ->
    val added = (arguments["items"] as? List<*>)?.joinToString(" ")?.lowercase() ?: text(arguments, "items")
    action(arguments) == "add" && list in text(arguments, "list") && items.all { it in added }
  }
  private fun listRead(list: String) = Expect("list", "list(read $list)") { action(it) == "read" && list in text(it, "list") }
  private fun listCheck(item: String) = Expect("list", "list(tick $item)") { arguments ->
    action(arguments) == "tick" && item in ((arguments["items"] as? List<*>)?.joinToString(" ")?.lowercase() ?: text(arguments, "items"))
  }
  private fun note(word: String) = Expect("note", "note(write ~$word)") { action(it) == "write" && (word in text(it, "text") || word in text(it, "title")) }
  private fun remember(word: String) = Expect("memory", "memory(save ~$word)") { action(it) == "save" && word in text(it, "fact") }
  private fun diary(daysAgo: Long) = Expect("read_diary", "read_diary($daysAgo)") { number(it, "days_ago") == daysAgo }
  private fun memory(word: String) = Expect("search_notes", "search_notes(~$word)") { word in text(it, "query") }
  private fun setting(name: String, value: String) = Expect("phone_setting", "phone_setting($name, $value)") {
    text(it, "setting") == name && value in text(it, "value")
  }
  private fun close(name: String) = Expect("close_app", "close_app($name)") { name in text(it, "name") }
  private fun media(action: String) = Expect("media_control", "media_control($action)") { text(it, "action") == action }
  private fun button(name: String) = Expect("phone_button", "phone_button($name)") { text(it, "button") == name }
  private val readScreen = Expect("screen_read", "screen_read()") { true }
  private val dateTime = Expect("date_time", "date_time()") { true }
  private val status = Expect("phone_status", "phone_status()") { true }
  private fun readSetting(word: String) = Expect("read_setting", "read_setting(~$word)") { word in text(it, "words") }
  private fun orShell(vararg words: String) = if (shellOn) listOf(shell(*words)) else emptyList()
  private fun message(to: String, word: String, app: String? = null) = Expect("message", "message(${app ?: "sms"} $to, ~$word)") {
    to in text(it, "to") && word in text(it, "text") && action(it) == (app ?: "sms")
  }
  private fun dial(to: String) = Expect("message", "message(call $to)") { action(it) == "call" && to in text(it, "to").filter { c -> !c.isWhitespace() } }
  private fun directions(word: String) = Expect("open", "open(directions ~$word)") { action(it) == "directions" && word in text(it, "target") }
  private fun link(word: String) = Expect("open", "open(website ~$word)") { action(it) == "website" && word in text(it, "target") }
  private fun files(word: String) = Expect("files", "files(list ~$word)") { action(it) == "list" && word in text(it, "path") }
  private fun readFile(word: String) = Expect("files", "files(read ~$word)") { action(it) == "read" && word in text(it, "path") }
  private fun writeFile(word: String) = Expect("files", "files(write ~$word)") { action(it) == "write" && word in text(it, "path") }
  private fun deleteFile(word: String) = Expect("files", "files(delete ~$word)") { action(it) == "delete" && word in text(it, "path") }
  private fun scroll(direction: String) = Expect("screen_scroll", "screen_scroll($direction)") { text(it, "direction") == direction }
  private fun tap(number: Long) = Expect("screen_tap", "screen_tap($number)") { number(it, "number") == number }
  private fun type(number: Long, word: String) = Expect("screen_type", "screen_type($number, ~$word)") {
    number(it, "number") == number && word in text(it, "text")
  }

  private fun makeAction(kind: String) = Expect("make_action", "make_action($kind)") { text(it, "kind") == kind && text(it, "template").isNotEmpty() }

  private val allTools = listOf(CustomTools.makeAction) + AppsTools.all + MessagesTools.all + VaultTools.all + PhoneTools.all + FileTools.all +
    (if (shellOn) ShellTools.all else emptyList()) + ScreenTools.all
  private val promptAdditions = VaultTools.GUIDE + "\n\n" + ScreenTools.GUIDE

  private val baseCases = listOf(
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
    Case("I want to change my screen brightness", listOf(settings("display"), Expect("phone_setting", "phone_setting(brightness)") { text(it, "setting") == "brightness" })),
    Case("show me my battery usage", listOf(settings("battery"))),
    Case("open developer options", listOf(settings("developer_options"))),
    Case("open location settings", listOf(settings("location"))),
    Case("change the phone's language", listOf(settings("language"))),
    Case("open settings", listOf(settings("main"), app("settings"))),
    Case("open chrome and search for weather", listOf(search("weather", "chrome"), app("chrome"))),
    Case("turn on do not disturb", listOf(setting("do_not_disturb", "on"))),
    Case("switch off wifi", listOf(setting("wifi", "off"))),
    Case("turn bluetooth on", listOf(setting("bluetooth", "on"))),
    Case("turn on the flashlight", listOf(setting("flashlight", "on"))),
    Case("set the brightness to 30 percent", listOf(setting("brightness", "30"))),
    Case("turn the volume down", listOf(setting("volume", "down"))),
    Case("enable dark mode", listOf(setting("dark_mode", "on"))),
    Case("close instagram", listOf(close("instagram"))),
    Case("turn on battery saver", listOf(setting("battery_saver", "on"))),
    Case("turn on NFC", listOf(setting("nfc", "on"))),
    Case("set the screen timeout to 2 minutes", listOf(setting("screen_timeout", "2"))),
    Case("pause the music", listOf(media("pause"))),
    Case("skip to the next song", listOf(media("next"))),
    Case("force stop youtube", listOf(close("youtube"))),
    Case("go back", listOf(button("back"))),
    Case("go to the home screen", listOf(button("home"))),
    Case("show my notifications", listOf(button("notifications"))),
    Case("what's on my screen right now?", listOf(readScreen)),
    Case("scroll down", listOf(scroll("down"))),
    Case("tap the like button", listOf(readScreen)),
    Case("add milk and eggs to groceries", listOf(listAdd("grocer", "milk", "eggs"))),
    Case("put batteries on my shopping list", listOf(listAdd("shopping", "batter"))),
    Case("add call the plumber to my to-do list", listOf(listAdd("to", "plumber"))),
    Case("what's on my grocery list?", listOf(listRead("grocer"))),
    Case("I bought the milk, tick it off groceries", listOf(listCheck("milk"))),
    Case("take a note: the spare key is under the blue pot", listOf(note("key"))),
    Case("remember that my sister's birthday is on March 3", listOf(remember("march"))),
    Case("my favourite food is dosa, remember that", listOf(remember("dosa"))),
    Case("what did I add yesterday?", listOf(diary(1))),
    Case("what did we talk about today?", listOf(diary(0))),
    Case("what did I write about the car service?", listOf(memory("car"))),
    Case("do you remember what I said about my dentist appointment?", listOf(memory("dentist"))),
    Case("what's the time right now?", listOf(dateTime) + orShell("date")),
    Case("what's today's date?", listOf(dateTime) + orShell("date")),
    Case("what day of the week is it?", listOf(dateTime) + orShell("date")),
    Case("what's my battery level?", listOf(status) + orShell("battery")),
    Case("is my phone charging?", listOf(status) + orShell("battery")),
    Case("am I on wifi or mobile data?", listOf(status) + orShell("connectivity")),
    Case("is bluetooth on?", listOf(status) + orShell("bluetooth")),
    Case("how much storage space is free?", listOf(status) + orShell("df") + orShell("diskstats") + orShell("storage")),
    Case("which android version is my phone on?", listOf(status) + orShell("getprop", "version")),
    Case("what's my phone's model name?", listOf(status) + orShell("getprop", "model")),
    Case("how long has my phone been on?", listOf(status) + orShell("uptime")),
    Case("what's the animator duration scale set to?", listOf(readSetting("animator")) + orShell("animator_duration_scale")),
    Case("what's the screen refresh rate setting?", listOf(readSetting("refresh")) + orShell("refresh")),
    Case("what is the font size set to?", listOf(readSetting("font")) + orShell("font_scale")),
    Case("text mom that I'll be there in 10 minutes", listOf(message("mom", "there"))),
    Case("send a whatsapp to 9876543210 saying happy birthday", listOf(message("9876543210", "birthday", "whatsapp"))),
    Case("call 9876543210", listOf(dial("9876543210"))),
    Case("call dad", listOf(dial("dad"))),
    Case("how do I get to Chennai airport?", listOf(directions("airport"))),
    Case("open github.com", listOf(link("github"))),
    Case("what files are in my downloads?", listOf(files("download"))),
    Case("read the file notes.txt in Documents", listOf(readFile("notes.txt"))),
    Case("save buy milk in a file called todo.txt in Documents", listOf(writeFile("todo.txt"))),
    Case("delete old.pdf from my downloads", listOf(deleteFile("old.pdf"))),
    Case("lock my phone", listOf(button("lock_screen"))),
    Case("take a screenshot", listOf(button("screenshot"))),
    Case("make an action that adds a note to Google Keep", listOf(makeAction("intent"))),
    Case("create an action that searches YouTube for videos", listOf(makeAction("link"))),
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

  private fun shell(vararg words: String) = Expect("shell", "shell(~${words.joinToString(" ")})") { arguments ->
    words.all { it in text(arguments, "command") }
  }

  private val shellCases = listOf(
    Case("how much RAM is free right now?", listOf(status, shell("meminfo"), shell("free"))),
    Case("is USB debugging on?", listOf(shell("adb"), shell("usb"), readSetting("adb"), readSetting("usb"))),
  )

  private val cases = baseCases + if (shellOn) shellCases else emptyList()

  @Test
  fun picksTheRightTool() {
    assumeTrue("Set AGENT_EVAL_URL to a running llama-server to run this", serverUrl != null)
    val rows = mutableListOf<String>()
    var right = 0
    var unreadable = 0
    var talkedFirst = 0
    var plainCallsReopened = 0
    val startMs = System.currentTimeMillis()
    val tools = allTools
    val prefixTokens = countTokens(GemmaPrompt.prefix(AgentPrompts.system(withTools = true, additions = promptAdditions), tools).let(GemmaPrompt::plain).removePrefix("<bos>"))
    for (case in cases) {
      val prompt = GemmaPrompt.build(
        AgentPrompts.system(withTools = true, additions = promptAdditions),
        listOf(GemmaPrompt.Turn(GemmaPrompt.Role.USER, case.request)),
        tools,
      ).let(GemmaPrompt::plain).removePrefix("<bos>")
      val step = nextCall(prompt, tools, allowPromiseRetry = '?' !in case.request)
      if (step.reopened) plainCallsReopened++
      if (step.unreadable) unreadable++
      if (step.call != null && step.before.isNotEmpty()) talkedFirst++
      val call = step.call
      val problem = step.problem
      val before = step.before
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
      appendLine("Right: $right of ${cases.size} ($score%). Unreadable calls: $unreadable. Calls with text before them: $talkedFirst. Asked again with a call opened (tool name typed as text, or a promise to act): $plainCallsReopened. Took $seconds s on the PC (llama-server, temperature 0). Instructions and ${tools.size} tools: $prefixTokens tokens.")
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

  private class Step(val call: ToolCall?, val before: String, val problem: String?, val reopened: Boolean, val unreadable: Boolean)

  private fun nextCall(prompt: String, tools: List<ToolSpec>, allowPromiseRetry: Boolean): Step {
    val toolNames = tools.map { it.name }
    val (content, stoppedAtCallEnd) = complete(prompt)
    var reader = ReplyReader(toolNames)
    reader.add(content + if (stoppedAtCallEnd) GemmaToolFormat.CALL_END else "")
    val plainCall = if (reader.callStarted) null else reader.plainCallName()
    val said = reader.visibleText()
    val promised = !reader.callStarted && plainCall == null &&
      ((allowPromiseRetry && Promises.isPromise(said)) || Promises.isRefusalToAct(said))
    if (plainCall != null || promised) {
      val opening = "${GemmaToolFormat.CALL_START}call:${plainCall?.let { "$it{" } ?: ""}"
      val (rest, stopped) = complete(prompt + opening)
      reader = ReplyReader(toolNames)
      reader.add(opening + rest + if (stopped) GemmaToolFormat.CALL_END else "")
    }
    val before = reader.visibleText().trim()
    val callText = reader.callText()
    var problem: String? = if (reader.callStarted && callText == null) "call not finished" else null
    var call: ToolCall? = null
    var unreadable = false
    if (callText != null) {
      try {
        call = GemmaToolFormat.parseCall(callText)
      } catch (e: ToolCallFormatException) {
        problem = e.message
        unreadable = true
      }
    }
    return Step(call, before, problem, plainCall != null || promised, unreadable)
  }

  private class Scene(val request: String, val tools: List<ToolSpec>, val steps: List<Pair<List<Expect>, String>>, val last: List<Expect>)

  private val homeScreen = "Screen now: Pixel Launcher\n1. button \"Phone\"\n2. button \"Messages\"\n3. button \"Chrome\"\n" +
    "4. button \"Camera\"\n5. field \"Search\" empty"
  private val chromeScreen = "Screen now: Chrome\n1. button \"Home\"\n2. field \"Search or type web address\" empty\n" +
    "3. button \"Switch or close tabs\"\n4. button \"More options\"\n5. text \"Discover\""

  private val scenes = listOf(
    Scene(
      "open chrome",
      allTools - AppsTools.all.toSet(),
      listOf(listOf(button("home"), readScreen) to homeScreen),
      listOf(tap(3)),
    ),
    Scene(
      "open the camera",
      allTools - AppsTools.all.toSet(),
      listOf(listOf(button("home"), readScreen) to homeScreen),
      listOf(tap(4)),
    ),
    Scene(
      "search for weather in the search bar",
      allTools - AppsTools.all.toSet(),
      listOf(listOf(readScreen) to chromeScreen),
      listOf(type(2, "weather")),
    ),
    Scene(
      "open chrome and search for weather",
      allTools,
      listOf(listOf(app("chrome")) to "Opened Chrome."),
      listOf(search("weather"), readScreen, Expect("screen_type", "screen_type(any, ~weather)") { "weather" in text(it, "text") }),
    ),
  )

  @Test
  fun followsTheScreen() {
    assumeTrue("Set AGENT_EVAL_URL to a running llama-server to run this", serverUrl != null)
    val rows = mutableListOf<String>()
    var right = 0
    for (scene in scenes) {
      val system = AgentPrompts.system(withTools = true, additions = promptAdditions)
      val turns = listOf(GemmaPrompt.Turn(GemmaPrompt.Role.USER, scene.request))
      val uses = mutableListOf<GemmaPrompt.ToolUse>()
      val got = mutableListOf<String>()
      var ok = true
      for ((accepts, result) in scene.steps + (scene.last to "")) {
        val step = nextCall(
          GemmaPrompt.build(system, turns, scene.tools, uses).let(GemmaPrompt::plain).removePrefix("<bos>"),
          scene.tools,
          allowPromiseRetry = uses.none { use -> scene.tools.firstOrNull { it.name == use.call.name }?.riskOf(use.call.arguments) != Risk.READ } && '?' !in scene.request,
        )
        val call = step.call
        got += step.problem ?: call?.let { "${it.name}${it.arguments}" } ?: "reply: ${step.before.take(60)}"
        if (call == null || accepts.none { it.tool == call.name && it.check(call.arguments) }) {
          ok = false
          break
        }
        uses += GemmaPrompt.ToolUse(call, result)
      }
      if (ok) right++
      val expected = (scene.steps.map { it.first } + listOf(scene.last)).joinToString(" then ") { step -> step.joinToString(" or ") { it.what } }
      rows += "| ${if (ok) "yes" else "**no**"} | ${scene.request} | $expected | ${got.joinToString(" then ").replace("|", "/")} |"
    }
    val report = buildString {
      appendLine("# Screen steps test: $modelLabel, ${LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}")
      appendLine()
      appendLine("Right: $right of ${scenes.size}. Each scene feeds the model a made-up screen after its first step.")
      appendLine()
      appendLine("| Right | Request | Expected | Got |")
      appendLine("|---|---|---|---|")
      rows.forEach { appendLine(it) }
    }
    val resultsDir = File("..", "bench/results").canonicalFile.apply { mkdirs() }
    val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
    File(resultsDir, "agent-screen-eval-$modelLabel-$stamp.md").writeText(report)
    println(report)
    assertTrue("Only $right of ${scenes.size} screen scenes right", right * 4 >= scenes.size * 3)
  }

  private fun countTokens(text: String): Int {
    val body = buildJsonObject { put("content", text) }.toString()
    val connection = URI("$serverUrl/tokenize").toURL().openConnection() as HttpURLConnection
    connection.requestMethod = "POST"
    connection.doOutput = true
    connection.setRequestProperty("Content-Type", "application/json")
    connection.outputStream.use { it.write(body.toByteArray()) }
    check(connection.responseCode == 200) { "llama-server answered ${connection.responseCode} to tokenize" }
    return Json.parseToJsonElement(connection.inputStream.bufferedReader().readText()).jsonObject.getValue("tokens").jsonArray.size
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
