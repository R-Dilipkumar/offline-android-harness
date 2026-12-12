package io.github.rdilipkumar.companion.connectors.data

/** Data Android itself keeps for every app to read, with the user's OK: its address is documented, unlike other apps'. */
data class AndroidDataKind(
  val what: String,
  val authority: String,
  val label: String,
  val words: Set<String>,
  val howToRead: String,
)

object AndroidData {
  val contacts = AndroidDataKind(
    what = "contacts",
    authority = "com.android.contacts",
    label = "Android's contacts (names and phone numbers)",
    words = setOf("contact", "contacts", "people", "phonebook", "number", "numbers", "phone", "dialer", "call"),
    howToRead = "read_data what=contacts find=a name",
  )
  val calendar = AndroidDataKind(
    what = "calendar",
    authority = "com.android.calendar",
    label = "Android's calendar events",
    words = setOf("calendar", "event", "events", "schedule", "meeting", "meetings", "agenda", "appointment"),
    howToRead = "read_data what=calendar find=words in the title",
  )
  val all = listOf(contacts, calendar)

  fun forWords(words: Collection<String>): List<AndroidDataKind> = all.filter { kind -> words.any { it in kind.words } }

  fun forAuthority(authority: String): AndroidDataKind? = all.firstOrNull { it.authority == authority }

  fun named(what: String): AndroidDataKind? = all.firstOrNull { it.what == what.trim().lowercase() }
}
