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
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object MessagesTools {
  val messageApps = listOf("sms", "whatsapp")

  val writeMessage = ToolSpec(
    name = "write_message",
    description = "Opens a new SMS or WhatsApp message to someone with the text already written. It doesn't send it: " +
      "the user taps send, or you tap it with the screen tools.",
    params = listOf(
      ToolParam("to", ParamType.TEXT, "A phone number, or a name from the user's contacts."),
      ToolParam("text", ParamType.TEXT, "The message."),
      ToolParam("app", ParamType.TEXT, "Which app to write it in. sms if the user didn't say.", required = false, choices = messageApps),
    ),
    risk = Risk.CHANGE,
  )

  val dial = ToolSpec(
    name = "dial",
    description = "Opens the phone app with someone's number ready to call. The user taps the call button.",
    params = listOf(ToolParam("to", ParamType.TEXT, "A phone number, or a name from the user's contacts.")),
    risk = Risk.CHANGE,
  )

  val directions = ToolSpec(
    name = "directions",
    description = "Opens the map app with directions to a place.",
    params = listOf(ToolParam("place", ParamType.TEXT, "Where to go, as the user said it.")),
    risk = Risk.CHANGE,
  )

  val all = listOf(writeMessage, dial, directions)
}

class MessagesConnector(private val context: Context, private val opener: ScreenOpener, private val contacts: Contacts) : Connector {
  override val id = "messages"
  override val title = "Messages, calls and maps"
  override val description =
    "Opens a new SMS or WhatsApp message with the text written, the dialer with a number ready, or directions in the map " +
      "app. Nothing is sent or called until you tap. Finding people by name needs Contacts access (Abilities tab)."
  override val onByDefault = true

  override val tools = listOf(
    Tool(MessagesTools.writeMessage) { writeMessage(it) },
    Tool(MessagesTools.dial) { dial(it) },
    Tool(MessagesTools.directions) { directions(it) },
  )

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

  private suspend fun directions(arguments: ToolArguments): String {
    val place = arguments.text("place")
    opener.start(Intent(Intent.ACTION_VIEW, Uri.parse(Links.directions(place))), "No map app or browser can show directions.", expectScreen = true)
    return "Opened directions to $place."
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
