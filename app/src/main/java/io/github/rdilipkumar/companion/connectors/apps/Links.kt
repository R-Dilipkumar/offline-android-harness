package io.github.rdilipkumar.companion.connectors.apps

import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import java.net.URLEncoder

object Links {
  private const val MIN_NUMBER_DIGITS = 3
  private val numberChars = Regex("[0-9+()\\-\\s.]+")
  private val leadingName = Regex("^([a-zA-Z][a-zA-Z0-9+.\\-]*):")

  fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

  fun isPhoneNumber(said: String): Boolean = numberChars.matches(said.trim()) && said.count(Char::isDigit) >= MIN_NUMBER_DIGITS

  /** Digits only, with a leading + kept, as dialers and SMS apps want them. */
  fun cleanNumber(said: String): String {
    val digits = said.filter(Char::isDigit)
    return if (said.trim().startsWith("+")) "+$digits" else digits
  }

  fun sms(number: String): String = "smsto:${encode(number)}"

  fun dial(number: String): String = "tel:${encode(number)}"

  /** [internationalNumber] starts with + and the country code, as WhatsApp needs. */
  fun whatsApp(internationalNumber: String, text: String): String =
    "https://wa.me/${internationalNumber.filter(Char::isDigit)}?text=${encode(text)}"

  fun directions(place: String): String = "https://www.google.com/maps/dir/?api=1&destination=${encode(place)}"

  fun webLink(said: String): String {
    val trimmed = said.trim()
    val beforeColon = leadingName.find(trimmed)?.groupValues?.get(1)
    if ("://" !in trimmed && beforeColon != null && '.' !in beforeColon && !beforeColon.equals("localhost", ignoreCase = true)) {
      throw ToolInputException("url must be a web address starting with https://, got \"$said\"")
    }
    val url = if ("://" in trimmed) trimmed else "https://$trimmed"
    val scheme = url.substringBefore("://").lowercase()
    if (scheme != "https" && scheme != "http") throw ToolInputException("url must be a web address starting with https://, got \"$said\"")
    if (url.substringAfter("://").isBlank() || url.any(Char::isWhitespace)) throw ToolInputException("url must be one web address, got \"$said\"")
    return url
  }
}
