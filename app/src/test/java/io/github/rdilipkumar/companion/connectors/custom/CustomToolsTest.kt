package io.github.rdilipkumar.companion.connectors.custom

import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.settings.ToolConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomToolsTest {
  private val readSetting = CustomTool(
    name = "global_setting",
    description = "Tells what a global setting is set to.",
    action = CustomAction.SHELL,
    template = "settings get global {key}",
    params = listOf(CustomParam("key", "The setting's name.")),
  )

  private val search = CustomTool(
    name = "youtube_search",
    description = "Searches YouTube.",
    action = CustomAction.LINK,
    template = "https://www.youtube.com/results?search_query={query}",
    params = listOf(CustomParam("query", "What to search for.")),
  )

  @Test
  fun anActionWithNoSavedSwitchesIsOffAndAsksUnlessItIsALink() {
    val blank = ToolConfig()
    val shell = CustomTools.spec(readSetting)
    val link = CustomTools.spec(search)
    assertFalse(blank.isOn(shell))
    assertTrue(blank.asksFirst(shell))
    assertFalse(blank.isOn(link))
    assertFalse(blank.asksFirst(link))
    val termux = CustomTools.spec(readSetting.copy(action = CustomAction.TERMUX))
    assertTrue(blank.asksFirst(termux))
    assertFalse(ToolConfig(on = true, askFirst = false).asksFirst(shell))
  }

  @Test
  fun switchOnActionNamesTheActionsThatAreOff() {
    val spec = CustomTools.switchOnAction(listOf(search))
    assertEquals(CustomTools.SWITCH_ON_ACTION, spec.name)
    assertTrue(spec.description, "youtube_search (Searches YouTube)" in spec.description)
    assertTrue("No action is switched off now." in CustomTools.switchOnAction(emptyList()).description)
  }

  @Test
  fun aGoodToolHasNoProblems() {
    assertEquals(emptyList<String>(), CustomTools.problems(readSetting, setOf("open_app")))
    assertEquals(emptyList<String>(), CustomTools.problems(search, setOf("open_app")))
  }

  @Test
  fun findsWhatsWrongInPlainWords() {
    fun problems(tool: CustomTool) = CustomTools.problems(tool, setOf("open_app"))
    assertTrue(problems(readSetting.copy(name = "Bad Name")).any { "name" in it })
    assertTrue(problems(readSetting.copy(name = "open_app")).any { "already called" in it })
    assertTrue(problems(readSetting.copy(description = " ")).any { "Say what the tool does" in it })
    assertTrue(problems(readSetting.copy(template = "settings get global x")).any { "isn't used" in it })
    assertTrue(problems(readSetting.copy(template = "settings get global {key} {other}")).any { "no value called other" in it })
    assertTrue(problems(readSetting.copy(template = "settings get global {key} | grep x")).any { "can't be used" in it })
    assertTrue(problems(readSetting.copy(template = "{key} get global")).any { "first word" in it })
    assertTrue(problems(readSetting.copy(params = readSetting.params + readSetting.params)).any { "Two values" in it })
    assertTrue(problems(search.copy(template = "file:///sdcard/{query}")).any { "private files" in it })
    assertTrue(problems(search.copy(template = "javascript:{query}")).any { "private files" in it })
    assertTrue(problems(search.copy(template = "www.youtube.com/{query}")).any { "its kind" in it })
  }

  @Test
  fun aValueStaysOneWordOfTheCommand() {
    val command = CustomTools.shellCommand(readSetting, mapOf("key" to "a b; reboot"))
    assertEquals(listOf("settings", "get", "global", "a b; reboot"), command)
  }

  @Test
  fun aValueIsEncodedInsideTheLink() {
    assertEquals(
      "https://www.youtube.com/results?search_query=lofi%20%26%20rain",
      CustomTools.link(search, mapOf("query" to "lofi & rain")),
    )
  }

  @Test
  fun aMissingValueIsReported() {
    assertThrows(ToolInputException::class.java) { CustomTools.shellCommand(readSetting, emptyMap()) }
  }

  @Test
  fun readsAModelDraftWithTextAroundIt() {
    val reply = "Here it is:\n{\"name\": \"wifi_ip\", \"description\": \"Tells the Wi-Fi IP address.\", \"action\": \"shell\", " +
      "\"template\": \"ip -4 addr show wlan0\", \"params\": [], \"extra\": 1}\nHope that helps!"
    val tool = CustomTools.parseDraft(reply)
    assertEquals("wifi_ip", tool.name)
    assertEquals(CustomAction.SHELL, tool.action)
    assertThrows(ToolDraftException::class.java) { CustomTools.parseDraft("I can't do that.") }
    assertThrows(ToolDraftException::class.java) { CustomTools.parseDraft("{\"name\": \"x\"}") }
  }

  @Test
  fun savedToolsReadBackTheSame() {
    assertEquals(listOf(readSetting, search), CustomTools.decodeAll(CustomTools.encodeAll(listOf(readSetting, search))))
  }
}
