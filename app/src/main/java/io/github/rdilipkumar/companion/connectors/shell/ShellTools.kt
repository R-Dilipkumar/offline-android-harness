package io.github.rdilipkumar.companion.connectors.shell

import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec

object ShellTools {
  val run = ToolSpec(
    name = "shell",
    description = "Runs one Android shell command on this phone with adb-level access, like dumpsys battery, settings put, " +
      "cmd or svc, and returns its output. Use it only for what your other tools can't do.",
    params = listOf(
      ToolParam("command", ParamType.TEXT, "One command with its arguments. No pipes, ; or &&."),
      ToolParam("find", ParamType.TEXT, "Only return output lines that contain this text, for example level.", required = false),
    ),
    risk = Risk.CHANGE,
  )

  val all = listOf(run)
}
