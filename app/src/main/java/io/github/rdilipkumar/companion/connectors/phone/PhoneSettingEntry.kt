package io.github.rdilipkumar.companion.connectors.phone

/** One Android setting, as `settings list` prints it. */
data class PhoneSettingEntry(val namespace: String, val name: String, val value: String) {
  /** 0 or 1: shown as a switch. */
  val isSwitch: Boolean get() = value == "0" || value == "1"

  companion object {
    val NAMESPACES = listOf("system", "secure", "global")

    fun parse(namespace: String, line: String): PhoneSettingEntry? {
      val equals = line.indexOf('=')
      if (equals <= 0) return null
      return PhoneSettingEntry(namespace, line.substring(0, equals).trim(), line.substring(equals + 1).trim())
    }

    /** Settings whose name, value or namespace has every word in [query], the closest names first. */
    fun search(all: List<PhoneSettingEntry>, query: String, max: Int): List<PhoneSettingEntry> {
      val words = query.lowercase().split(Regex("[\\s_.]+")).filter { it.isNotEmpty() }
      if (words.isEmpty()) return all.take(max)
      return all
        .filter { entry ->
          val text = "${entry.namespace} ${entry.name.replace('_', ' ')} ${entry.name} ${entry.value}".lowercase()
          words.all { it in text }
        }
        .sortedWith(compareBy({ !words.all { word -> word in it.name.lowercase() } }, { it.name.length }))
        .take(max)
    }
  }
}
