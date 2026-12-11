package io.github.rdilipkumar.companion.connectors.apps

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.Need
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object MessagesTools {
  val messageApps = listOf("sms", "whatsapp")
  val actions = listOf("sms", "whatsapp", "call")

  val message = ToolSpec(
    name = "message",
    description = "Opens a new SMS or WhatsApp message with the text written, or the dialer with a number ready to call. " +
      "Nothing is sent or called: the user taps send or call.",
    params = listOf(
      ToolParam("action", ParamType.TEXT, "sms if the user didn't say which.", choices = actions),
      ToolParam("to", ParamType.TEXT, "A phone number, or a name from the user's contacts."),
      ToolParam("text", ParamType.TEXT, "The message. Leave it out for a call.", required = false),
    ),
    risk = Risk.CHANGE,
    onByDefault = false,
    needs = setOf(Need.CONTACTS),
  )

  val all = listOf(message)
}

class MessagesConnector(private val context: Context, private val opener: ScreenOpener, private val contacts: Contacts) : Connector {
  override val id = "messages"
  override val title = "Messages and calls"
  override val description =
    "Opens a new SMS or WhatsApp message with the text written, or the dialer with a number ready. Nothing is sent or " +
      "called until you tap. Finding people by name needs Contacts access (Abilities tab)."
  override val onByDefault = true

  override val tools = listOf(
    Tool(MessagesTools.message) { message(it) },
  )

  private suspend fun message(arguments: ToolArguments): String =
    when (val action = arguments.action(MessagesTools.actions)) {
      "call" -> dial(arguments)
      else -> writeMessage(ToolArguments(mapOf("to" to arguments.text("to"), "text" to arguments.text("text"), "app" to action)))
    }

  private suspend fun writeMessage(arguments: ToolArguments): String {
    val person = contacts.numberFor(arguments.text("to"))
    val text = arguments.text("text")
    return when (val app = arguments.textOrNull("app")?.lowercase()?.trim() ?: "sms") {
      "sms", "text", "message", "messages" -> {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse(Links.sms(person.number))).putExtra("sms_body", text)
        opener.start(intent, "No SMS app on this phone can write messages.", expectScreen = true)
        "Opened an SMS to ${person.name} with the message written. It isn't sent yet."
      }
      "whatsapp" -> {
        val whatsApp = WHATSAPP_PACKAGES.firstOrNull(::isInstalled) ?: throw ToolFailure("WhatsApp isn't installed.")
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(Links.whatsApp(contacts.international(person.number), text))).setPackage(whatsApp)
        opener.start(intent, "WhatsApp couldn't open the chat.", expectScreen = true)
        "Opened a WhatsApp chat with ${person.name} with the message written. It isn't sent yet."
      }
      else -> throw ToolInputException("app must be one of ${MessagesTools.messageApps.joinToString()}, got \"$app\"")
    }
  }

  private suspend fun dial(arguments: ToolArguments): String {
    val person = contacts.numberFor(arguments.text("to"))
    opener.start(Intent(Intent.ACTION_DIAL, Uri.parse(Links.dial(person.number))), "No phone app can dial.", expectScreen = true)
    return "Opened the dialer with ${person.name}'s number. The user taps call."
  }

  private fun isInstalled(packageName: String): Boolean = try {
    context.packageManager.getPackageInfo(packageName, 0)
    true
  } catch (_: PackageManager.NameNotFoundException) {
    false
  }

  private companion object {
    val WHATSAPP_PACKAGES = listOf("com.whatsapp", "com.whatsapp.w4b")
  }
}
