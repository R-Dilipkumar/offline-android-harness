package io.github.rdilipkumar.companion.agent.tools

import io.github.rdilipkumar.companion.agent.GemmaPrompt
import io.github.rdilipkumar.companion.agent.GemmaPrompt.Role
import io.github.rdilipkumar.companion.agent.GemmaPrompt.ToolUse
import io.github.rdilipkumar.companion.agent.GemmaPrompt.Turn
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class GemmaToolFormatTest {
  private val q = GemmaToolFormat.QUOTE

  private val openApp = ToolSpec(
    "open_app",
    "Opens an app on the phone.",
    listOf(ToolParam("name", ParamType.TEXT, "App name as the user said it.")),
    Risk.CHANGE,
  )
  private val setTimer = ToolSpec(
    "set_timer",
    "Starts a countdown timer.",
    listOf(
      ToolParam("seconds", ParamType.WHOLE_NUMBER, "Length in seconds."),
      ToolParam("label", ParamType.TEXT, "Optional name for the timer.", required = false),
    ),
    Risk.CHANGE,
  )
  private val openSettings = ToolSpec(
    "open_settings",
    "Opens a settings page.",
    listOf(ToolParam("page", ParamType.TEXT, "Which page.", choices = listOf("wifi", "bluetooth"))),
    Risk.CHANGE,
  )
  private val goHome = ToolSpec("go_home", "Shows the home screen.", emptyList(), Risk.CHANGE)

  private val systemWithTools =
    "<bos><|turn>system\nYou run the phone." +
      "<|tool>declaration:open_app{description:${q}Opens an app on the phone.$q,parameters:{properties:{name:{description:${q}App name as the user said it.$q,type:${q}STRING$q}},required:[${q}name$q],type:${q}OBJECT$q}}<tool|>" +
      "<|tool>declaration:set_timer{description:${q}Starts a countdown timer.$q,parameters:{properties:{label:{description:${q}Optional name for the timer.$q,type:${q}STRING$q},seconds:{description:${q}Length in seconds.$q,type:${q}INTEGER$q}},required:[${q}seconds$q],type:${q}OBJECT$q}}<tool|>" +
      "<|tool>declaration:open_settings{description:${q}Opens a settings page.$q,parameters:{properties:{page:{description:${q}Which page.$q,enum:[${q}wifi$q,${q}bluetooth$q],type:${q}STRING$q}},required:[${q}page$q],type:${q}OBJECT$q}}<tool|>" +
      "<turn|>\n"

  private val tools = listOf(openApp, setTimer, openSettings)
  private val openChrome = ToolUse(ToolCall("open_app", mapOf("name" to "Chrome")), "Opened Chrome.")
  private val openChromeText =
    "<|tool_call>call:open_app{name:${q}Chrome$q}<tool_call|><|tool_response>response:open_app{value:${q}Opened Chrome.$q}<tool_response|>"

  @Test
  fun firstStepMatchesTheModelsTemplate() {
    assertEquals(
      systemWithTools + "<|turn>user\nopen chrome<turn|>\n<|turn>model\n",
      plainBuild("You run the phone.", listOf(Turn(Role.USER, "open chrome")), tools),
    )
  }

  @Test
  fun stepAfterAToolAnswerMatchesTheModelsTemplate() {
    assertEquals(
      systemWithTools + "<|turn>user\nopen chrome<turn|>\n<|turn>model\n" + openChromeText,
      plainBuild("You run the phone.", listOf(Turn(Role.USER, "open chrome")), tools, listOf(openChrome)),
    )
  }

  @Test
  fun finishedToolTurnMatchesTheModelsTemplate() {
    val turns = listOf(
      Turn(Role.USER, "open chrome"),
      Turn(Role.MODEL, "Chrome is open.", listOf(openChrome)),
      Turn(Role.USER, "thanks"),
    )
    assertEquals(
      systemWithTools + "<|turn>user\nopen chrome<turn|>\n<|turn>model\n" + openChromeText +
        "Chrome is open.<turn|>\n<|turn>user\nthanks<turn|>\n<|turn>model\n",
      plainBuild("You run the phone.", turns, tools),
    )
  }

  @Test
  fun numbersAndOptionalTextMatchTheModelsTemplate() {
    val use = ToolUse(ToolCall("set_timer", mapOf("seconds" to 300L, "label" to "tea")), "Timer set.")
    assertEquals(
      systemWithTools + "<|turn>user\nopen chrome<turn|>\n<|turn>model\n" +
        "<|tool_call>call:set_timer{label:${q}tea$q,seconds:300}<tool_call|><|tool_response>response:set_timer{value:${q}Timer set.$q}<tool_response|>",
      plainBuild("You run the phone.", listOf(Turn(Role.USER, "open chrome")), tools, listOf(use)),
    )
  }

  @Test
  fun toolWithoutParamsAndTwoStepsMatchTheModelsTemplate() {
    val steps = listOf(
      ToolUse(ToolCall("go_home", emptyMap()), "Done."),
      ToolUse(ToolCall("open_app", mapOf("name" to "Chrome", "Zeta" to true, "fast" to 1.5)), "Opened Chrome."),
    )
    assertEquals(
      "<bos><|turn>system\nS" +
        "<|tool>declaration:go_home{description:${q}Shows the home screen.$q,parameters:{type:${q}OBJECT$q}}<tool|>" +
        "<|tool>declaration:open_app{description:${q}Opens an app on the phone.$q,parameters:{properties:{name:{description:${q}App name as the user said it.$q,type:${q}STRING$q}},required:[${q}name$q],type:${q}OBJECT$q}}<tool|>" +
        "<turn|>\n<|turn>user\ngo home then open chrome<turn|>\n<|turn>model\n" +
        "<|tool_call>call:go_home{}<tool_call|><|tool_response>response:go_home{value:${q}Done.$q}<tool_response|>" +
        "<|tool_call>call:open_app{fast:1.5,name:${q}Chrome$q,Zeta:true}<tool_call|><|tool_response>response:open_app{value:${q}Opened Chrome.$q}<tool_response|>",
      plainBuild("S", listOf(Turn(Role.USER, "go home then open chrome")), listOf(goHome, openApp), steps),
    )
  }

  @Test
  fun listInputMatchesTheModelsTemplate() {
    val listAdd = ToolSpec(
      "list_add",
      "Adds items to a list.",
      listOf(
        ToolParam("list", ParamType.TEXT, "List name."),
        ToolParam("items", ParamType.TEXT_LIST, "Things to add."),
      ),
      Risk.CHANGE,
    )
    val use = ToolUse(ToolCall("list_add", mapOf("list" to "Groceries", "items" to listOf("Milk", "Eggs"))), "Added Milk, Eggs to Groceries.")
    assertEquals(
      "<bos><|turn>system\nS" +
        "<|tool>declaration:list_add{description:${q}Adds items to a list.$q,parameters:{properties:{items:{description:${q}Things to add.$q,items:{type:${q}STRING$q},type:${q}ARRAY$q},list:{description:${q}List name.$q,type:${q}STRING$q}},required:[${q}list$q,${q}items$q],type:${q}OBJECT$q}}<tool|>" +
        "<turn|>\n<|turn>user\nadd milk and eggs to groceries<turn|>\n<|turn>model\n" +
        "<|tool_call>call:list_add{items:[${q}Milk$q,${q}Eggs$q],list:${q}Groceries$q}<tool_call|><|tool_response>response:list_add{value:${q}Added Milk, Eggs to Groceries.$q}<tool_response|>",
      plainBuild("S", listOf(Turn(Role.USER, "add milk and eggs to groceries")), listOf(listAdd), listOf(use)),
    )
  }

  @Test
  fun readsWhatTheModelWrites() {
    assertEquals(
      ToolCall("set_timer", mapOf("label" to "pasta water", "seconds" to 600L)),
      GemmaToolFormat.parseCall("call:set_timer{label:${q}pasta water$q,seconds:600}"),
    )
    assertEquals(ToolCall("go_home", emptyMap()), GemmaToolFormat.parseCall("call:go_home{}"))
    assertEquals(ToolCall("screen", mapOf("action" to "tap", "number" to 3L)), GemmaToolFormat.parseCall("call:screen:tap{number:3}"))
    assertEquals(ToolCall("screen", mapOf("action" to "read")), GemmaToolFormat.parseCall("call:screen:tap{action:${q}read$q}"))
    assertEquals(
      ToolCall("x", mapOf("on" to false, "level" to 0.5, "items" to listOf("a", "b"), "inner" to mapOf("k" to 1L))),
      GemmaToolFormat.parseCall("call:x{on:false, level:0.5, items:[${q}a$q,${q}b$q], inner:{k:1}}"),
    )
  }

  @Test
  fun callTextRoundTrips() {
    val call = ToolCall("web_search", mapOf("query" to "weather in Chennai", "app" to "Chrome"))
    val text = GemmaToolFormat.call(call)
    val inner = text.removePrefix(GemmaToolFormat.CALL_START).removeSuffix(GemmaToolFormat.CALL_END)
    assertEquals(call, GemmaToolFormat.parseCall(GemmaPrompt.plain(inner)))
  }

  @Test
  fun brokenCallsFailWithAReason() {
    listOf(
      "open_app{name:${q}Chrome$q}",
      "call:open_app{name:${q}Chrome}",
      "call:open_app{name:Chrome}",
      "call:open_app{name:${q}Chrome$q",
      "call:{name:${q}Chrome$q}",
      "call:open_app{name:${q}Chrome$q} and more",
      "call:screen:{number:3}",
    ).forEach { broken ->
      assertThrows(broken, ToolCallFormatException::class.java) { GemmaToolFormat.parseCall(broken) }
    }
  }
}

/** The prompt as the template renders it: without the marks for plain text, which only this app's tokenizer reads. */
private fun plainBuild(
  system: String,
  turns: List<io.github.rdilipkumar.companion.agent.GemmaPrompt.Turn>,
  tools: List<io.github.rdilipkumar.companion.agent.tools.ToolSpec> = emptyList(),
  unfinished: List<io.github.rdilipkumar.companion.agent.GemmaPrompt.ToolUse> = emptyList(),
): String = io.github.rdilipkumar.companion.agent.GemmaPrompt.plain(
  io.github.rdilipkumar.companion.agent.GemmaPrompt.build(system, turns, tools, unfinished),
)
