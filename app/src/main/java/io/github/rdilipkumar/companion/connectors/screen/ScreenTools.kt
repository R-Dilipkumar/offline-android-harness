package io.github.rdilipkumar.companion.connectors.screen

import io.github.rdilipkumar.companion.agent.tools.Need
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.OutsideText
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object ScreenTools {
  val directions = listOf("down", "up", "left", "right")
  val buttons = listOf("back", "home", "recent_apps", "notifications", "quick_settings", "lock_screen", "screenshot")

  val read = ToolSpec(
    name = "screen_read",
    description = "Shows what is on the screen now as a numbered list, so you can tap or type by number.",
    params = emptyList(),
    risk = Risk.READ,
    bringsOutsideText = OutsideText.THIS_REPLY,
    needs = setOf(Need.SCREEN_CONTROL),
  )

  val tap = ToolSpec(
    name = "screen_tap",
    description = "Taps an item from the latest screen list.",
    params = listOf(
      ToolParam("number", ParamType.WHOLE_NUMBER, "The item's number in the latest screen list."),
      ToolParam("hold", ParamType.YES_NO, "true to press and hold instead of a short tap.", required = false),
    ),
    risk = Risk.CHANGE,
    bringsOutsideText = OutsideText.THIS_REPLY,
    needs = setOf(Need.SCREEN_CONTROL),
  )

  val type = ToolSpec(
    name = "screen_type",
    description = "Types text into a field from the latest screen list, replacing what was in it.",
    params = listOf(
      ToolParam("number", ParamType.WHOLE_NUMBER, "The field's number in the latest screen list."),
      ToolParam("text", ParamType.TEXT, "The text to type."),
      ToolParam("enter", ParamType.YES_NO, "true to press Enter after typing, for example to search.", required = false),
    ),
    risk = Risk.CHANGE,
    bringsOutsideText = OutsideText.THIS_REPLY,
    needs = setOf(Need.SCREEN_CONTROL),
  )

  val scroll = ToolSpec(
    name = "screen_scroll",
    description = "Scrolls or swipes the screen. down shows what is further down, right shows what is further right.",
    params = listOf(
      ToolParam("direction", ParamType.TEXT, "Which way to move.", choices = directions),
      ToolParam("number", ParamType.WHOLE_NUMBER, "A list's number in the latest screen list, only if there are several lists.", required = false),
    ),
    risk = Risk.CHANGE,
    bringsOutsideText = OutsideText.THIS_REPLY,
    needs = setOf(Need.SCREEN_CONTROL),
  )

  val button = ToolSpec(
    name = "phone_button",
    description = "Presses one of the phone's own buttons, like back or home.",
    params = listOf(ToolParam("button", ParamType.TEXT, "Which button to press.", choices = buttons)),
    risk = Risk.CHANGE,
    bringsOutsideText = OutsideText.THIS_REPLY,
    needs = setOf(Need.SCREEN_CONTROL),
  )

  val all = listOf(read, tap, type, scroll, button)

  const val GUIDE =
    "To do something inside an app that your other tools can't do, first use screen_read to see the screen as a " +
      "numbered list, then screen_tap, screen_type or screen_scroll with a number from the newest list. Each of them " +
      "gives you the new screen. Without open_app, open an app by pressing home with phone_button and tapping its icon."
}
