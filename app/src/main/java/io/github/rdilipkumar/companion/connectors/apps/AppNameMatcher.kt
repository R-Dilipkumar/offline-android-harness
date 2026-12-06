package io.github.rdilipkumar.companion.connectors.apps

data class InstalledApp(val label: String, val packageName: String)

sealed interface AppMatch {
  data class Found(val app: InstalledApp) : AppMatch
  data class Several(val apps: List<InstalledApp>) : AppMatch
  data object None : AppMatch
}

object AppNameMatcher {
  private const val MIN_PART_LENGTH = 3
  private const val MAX_CHOICES_SHOWN = 5

  fun match(spokenName: String, apps: List<InstalledApp>): AppMatch {
    val wanted = normalize(spokenName)
    if (wanted.isEmpty()) return AppMatch.None
    val labelled = apps.map { it to normalize(it.label) }.filter { it.second.isNotEmpty() }

    pick(labelled.filter { it.second == wanted })?.let { return it }
    if (wanted.length >= MIN_PART_LENGTH) {
      pick(labelled.filter { wanted in it.second })?.let { return it }
    }
    val inside = labelled.filter { it.second.length >= MIN_PART_LENGTH && it.second in wanted }
    if (inside.isNotEmpty()) {
      val longest = inside.maxOf { it.second.length }
      val tied = inside.filter { it.second.length == longest }
      val endingTheName = tied.filter { wanted.endsWith(it.second) }
      pick(if (endingTheName.size == 1) endingTheName else tied)?.let { return it }
    }
    val allowedTypos = if (wanted.length <= 4) 1 else 2
    val near = labelled.map { it to editDistance(wanted, it.second) }.filter { it.second <= allowedTypos }
    if (near.isNotEmpty()) {
      val best = near.minOf { it.second }
      pick(near.filter { it.second == best }.map { it.first })?.let { return it }
    }
    return AppMatch.None
  }

  private fun pick(candidates: List<Pair<InstalledApp, String>>): AppMatch? {
    val apps = candidates.map { it.first }.distinctBy { it.packageName }
    return when (apps.size) {
      0 -> null
      1 -> AppMatch.Found(apps.single())
      else -> AppMatch.Several(apps.sortedBy { it.label.lowercase() }.take(MAX_CHOICES_SHOWN))
    }
  }

  private fun normalize(name: String): String = name.lowercase().filter { it.isLetterOrDigit() }

  private fun editDistance(a: String, b: String): Int {
    var previous = IntArray(b.length + 1) { it }
    for (i in 1..a.length) {
      val current = IntArray(b.length + 1)
      current[0] = i
      for (j in 1..b.length) {
        val substitution = previous[j - 1] + if (a[i - 1] == b[j - 1]) 0 else 1
        current[j] = minOf(previous[j] + 1, current[j - 1] + 1, substitution)
      }
      previous = current
    }
    return previous[b.length]
  }
}
