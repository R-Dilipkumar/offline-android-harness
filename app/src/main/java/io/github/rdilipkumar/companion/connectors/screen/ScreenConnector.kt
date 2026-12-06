package io.github.rdilipkumar.companion.connectors.screen

import android.util.Log
import io.github.rdilipkumar.companion.agent.Approvals
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException

private const val TAG = "Companion"

class ScreenConnector(private val approvals: Approvals) : Connector {
  override val id = "screen"
  override val title = "Screen and touch"
  override val description =
    "Reads the screen and taps, types and scrolls in other apps for you. Needs Screen control turned on below. " +
      "Asks you first before it taps things like Send, Pay or Delete."
  override val onByDefault = true

  override val tools = listOf(
    Tool(ScreenTools.read) { service().read() },
    Tool(ScreenTools.tap) { tap(it) },
    Tool(ScreenTools.type) { type(it) },
    Tool(ScreenTools.scroll) { scroll(it) },
    Tool(ScreenTools.button) { service().press(it.text("button")) },
  )

  override suspend fun promptAddition(): String = ScreenTools.GUIDE

  private suspend fun tap(arguments: ToolArguments): String {
    val service = service()
    service.newScreenIfOutdated()?.let { return outdated("tapped", it) }
    val item = service.item(arguments.wholeNumber("number"))
    if (RiskyActions.isRiskyTap(item.label)) confirm("Tap ${item.describe()}?")
    return service.tap(item, arguments.yesNoOrNull("hold") ?: false)
  }

  private suspend fun type(arguments: ToolArguments): String {
    val service = service()
    val number = arguments.wholeNumber("number")
    val newScreen = service.newScreenIfOutdated()
    val item = if (newScreen != null) {
      service.onlyField() ?: return outdated("typed", newScreen)
    } else {
      val chosen = service.item(number)
      if (chosen.role == ItemRole.TEXT || chosen.role == ItemRole.LIST) service.onlyField() ?: chosen else chosen
    }
    val text = arguments.text("text")
    val enter = arguments.yesNoOrNull("enter") ?: RiskyActions.isSearchField(item.label)
    if (enter && RiskyActions.isMessageField(item.label)) confirm("Type \"$text\" into ${item.describe()} and press Enter? That may send it.")
    return service.type(item, text, enter)
  }

  private suspend fun scroll(arguments: ToolArguments): String {
    val service = service()
    val direction = arguments.text("direction").lowercase()
    if (direction !in ScreenTools.directions) {
      throw ToolInputException("direction must be one of ${ScreenTools.directions.joinToString()}, got \"$direction\"")
    }
    val number = arguments.wholeNumberOrNull("number")
    if (number != null) service.newScreenIfOutdated()?.let { return outdated("scrolled", it) }
    return service.scroll(direction, number?.let(service::item))
  }

  private fun outdated(action: String, screen: String): String =
    "Nothing was $action yet, because you didn't have the newest screen list. Here it is; use its numbers.\n$screen"

  private suspend fun confirm(question: String) {
    Log.i(TAG, "Asking the user first: $question")
    if (!approvals.ask(question)) throw ToolFailure("The user said no, so it wasn't done.")
  }

  private fun service(): ScreenService = ScreenService.current.value
    ?: throw ToolFailure("Screen control is off, so the screen can't be read or touched. The user can turn it on in Settings.")
}

object RiskyActions {
  private val riskyTap = Regex(
    "\\b(send|pay|buy|purchase|order|checkout|delete|remove|uninstall|transfer|post|publish|submit|confirm|call|" +
      "unsubscribe|log ?out|sign ?out|reset|erase|format|block|report)\\b",
    RegexOption.IGNORE_CASE,
  )
  private val messageField = Regex("\\b(message|reply|comment|chat|post|tweet|email|mail)\\b", RegexOption.IGNORE_CASE)
  private val searchField = Regex("\\bsearch", RegexOption.IGNORE_CASE)

  fun isSearchField(label: String): Boolean = searchField.containsMatchIn(label)

  fun isRiskyTap(label: String): Boolean = riskyTap.containsMatchIn(label)

  fun isMessageField(label: String): Boolean = messageField.containsMatchIn(label)
}
