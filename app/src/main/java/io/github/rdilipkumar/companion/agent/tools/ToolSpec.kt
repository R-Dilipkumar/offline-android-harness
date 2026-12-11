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
  /** The highest risk of any of its actions. */
  val risk: Risk,
  /** For tools with an action choice: actions that are safer than [risk], like reading a list. */
  val actionRisks: Map<String, Risk> = emptyMap(),
  /** Part of the small core that's on from the start; the rest is switched on by the user when they need it. */
  val onByDefault: Boolean = true,
  /** What it needs on the phone, like Shizuku, so Abilities can show what to set up. */
  val needs: Set<Need> = emptySet(),
) {
  fun riskOf(arguments: Map<String, Any?>): Risk =
    arguments[ACTION]?.toString()?.trim()?.lowercase()?.let(actionRisks::get) ?: risk

  companion object {
    const val ACTION = "action"
  }
}
