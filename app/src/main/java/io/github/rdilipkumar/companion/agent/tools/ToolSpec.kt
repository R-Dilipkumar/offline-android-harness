package io.github.rdilipkumar.companion.agent.tools

enum class ParamType(val gemmaName: String) {
  TEXT("STRING"),
  WHOLE_NUMBER("INTEGER"),
  YES_NO("BOOLEAN"),
  TEXT_LIST("ARRAY"),
}

data class ToolParam(
  val name: String,
  val type: ParamType,
  val description: String,
  val required: Boolean = true,
  val choices: List<String> = emptyList(),
)

enum class Risk { READ, CHANGE, DANGER }

data class ToolSpec(
  val name: String,
  val description: String,
  val params: List<ToolParam>,
  val risk: Risk,
)
