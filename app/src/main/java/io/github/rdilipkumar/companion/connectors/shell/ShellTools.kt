package io.github.rdilipkumar.companion.connectors.shell

import io.github.rdilipkumar.companion.agent.tools.Need
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.OutsideText
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object ShellTools {
  val run = ToolSpec(
    name = "shell",
    description = "Runs one Android shell command on this phone with adb-level access and returns its output. Use it to " +
      "read or change anything on the phone that your other tools can't: any setting, even developer options (settings " +
      "get or put), how a part of the phone is doing (dumpsys), phone properties (getprop), and apps (pm, am).",
    params = listOf(
      ToolParam("command", ParamType.TEXT, "One command with its arguments. No pipes, ; or &&."),
      ToolParam("find", ParamType.TEXT, "Only return output lines that contain this text, for example level.", required = false),
    ),
    risk = Risk.CHANGE,
    needs = setOf(Need.SHIZUKU),
    bringsOutsideText = OutsideText.KEPT,
    sendsOut = { arguments -> ShellPolicy.sendsOut(arguments["command"]?.toString().orEmpty()) },
  )

  val all = listOf(run)
}
