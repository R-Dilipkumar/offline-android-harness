package io.github.rdilipkumar.companion.agent.tools

/** Something a tool needs on the phone before it can work. Abilities shows each unmet one with a way to set it up. */
enum class Need(val missing: String) {
  CONTACTS("Needs Contacts access"),
  ALL_FILES("Needs All files access"),
  SCREEN_CONTROL("Needs screen control"),
  SHIZUKU("Needs Shizuku"),
  TERMUX("Needs the Termux app and its permission"),
}
