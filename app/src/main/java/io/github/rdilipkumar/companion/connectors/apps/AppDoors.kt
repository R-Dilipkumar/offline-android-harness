package io.github.rdilipkumar.companion.connectors.apps

/** One intent filter of an app's screen: what it accepts from other apps. */
data class Door(
  val action: String,
  val schemes: Set<String> = emptySet(),
  val hosts: Set<String> = emptySet(),
  val mimeTypes: Set<String> = emptySet(),
)

/** What an app's manifest offers other apps: the doors of its screens, the services they can start, its shared data. */
data class AppParts(val doors: List<Door>, val services: List<String>, val authorities: List<String>)

object AppDoors {
  const val MAX_DOORS = 14
  private const val MAX_KINDS = 3
  private const val MAIN = "android.intent.action.MAIN"
  private val webSchemes = setOf("http", "https")
  private val first = listOf("DIAL", "VIEW", "SEND", "SENDTO", "SEARCH", "INSERT", "EDIT", "PICK", "SET_ALARM", "SET_TIMER", "SHOW_ALARMS")
    .map { "android.intent.action.$it" }

  /** One line per action the app accepts, most useful first, with the data each one takes. */
  fun summarize(doors: List<Door>): List<String> {
    val byAction = doors.filter { it.action != MAIN }.groupBy { it.action }
    val ordered = byAction.keys.sortedWith(compareBy({ first.indexOf(it).let { at -> if (at < 0) first.size else at } }, { it }))
    return ordered.take(MAX_DOORS).map { action ->
      val group = byAction.getValue(action)
      val schemes = group.flatMap { it.schemes }.toSet()
      val hosts = group.flatMap { it.hosts }.filter { '.' in it }.toSet()
      val kinds = buildList {
        addAll((schemes - webSchemes).sorted().map { "$it:" })
        if (hosts.isNotEmpty() && schemes.any { it in webSchemes }) add("web links on ${hosts.sorted().take(MAX_KINDS).joinToString()}")
        addAll(group.flatMap { it.mimeTypes }.toSet().sorted())
      }
      val shown = kinds.take(MAX_KINDS + 2).joinToString() + if (kinds.size > MAX_KINDS + 2) ", …" else ""
      "- ${Doors.shortAction(action)}${if (shown.isEmpty()) "" else ": $shown"}"
    } + if (ordered.size > MAX_DOORS) listOf("- and ${ordered.size - MAX_DOORS} more") else emptyList()
  }

  /** A filled-in `do` call for the app's most useful door, so the model sees the shape. */
  fun example(packageName: String, doors: List<Door>): String? {
    val door = doors.filter { it.action != MAIN }.minByOrNull { first.indexOf(it.action).let { at -> if (at < 0) first.size else at } } ?: return null
    val action = Doors.shortAction(door.action)
    val scheme = (door.schemes - webSchemes).firstOrNull()
    val target = when {
      scheme == "tel" -> " target=tel:123"
      scheme != null -> " target=$scheme:…"
      else -> ""
    }
    val type = if (scheme == null) door.mimeTypes.firstOrNull { '*' !in it }?.let { " type=$it" } ?: "" else ""
    return "do action=$action$target$type app=$packageName"
  }
}
