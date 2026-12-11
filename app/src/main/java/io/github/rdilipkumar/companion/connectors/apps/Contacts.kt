package io.github.rdilipkumar.companion.connectors.apps

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import java.util.Locale

data class ContactNumber(val name: String, val number: String, val mobile: Boolean)

/** Finds people's numbers in the phone's contacts. Reading them needs the Contacts permission, asked for in Abilities. */
class Contacts(private val context: Context) {
  fun hasAccess(): Boolean = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

  /** The number to use for [said]: itself when it's a number, otherwise the one contact it names. */
  fun numberFor(said: String): ContactNumber {
    if (Links.isPhoneNumber(said)) return ContactNumber(said.trim(), Links.cleanNumber(said), mobile = true)
    if (!hasAccess()) {
      throw ToolFailure(
        "Finding \"$said\" needs Contacts access, which is off. The user can allow it in the Abilities tab, or say the number.",
      )
    }
    val found = search(said)
    if (found.isEmpty()) throw ToolFailure("No contact is called \"$said\".")
    val people = found.map { it.name }.distinct()
    if (people.size > 1) throw ToolFailure("Several contacts match \"$said\": ${people.take(MAX_NAMES).joinToString()}. Ask the user which one.")
    return found.firstOrNull { it.mobile } ?: found.first()
  }

  /** [number] with + and its country code, guessing the country from the SIM when it's missing. */
  fun international(number: String): String {
    if (number.startsWith("+")) return number
    val telephony = context.getSystemService(TelephonyManager::class.java)
    val country = listOf(telephony?.simCountryIso, telephony?.networkCountryIso, Locale.getDefault().country)
      .firstOrNull { !it.isNullOrBlank() }?.uppercase(Locale.ROOT)
    return country?.let { PhoneNumberUtils.formatNumberToE164(number, it) }
      ?: throw ToolFailure("WhatsApp needs the number with its country code, like +91 98765 43210.")
  }

  private fun search(name: String): List<ContactNumber> {
    val uri = Uri.withAppendedPath(Phone.CONTENT_FILTER_URI, Uri.encode(name))
    val columns = arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER, Phone.TYPE)
    val found = mutableListOf<ContactNumber>()
    context.contentResolver.query(uri, columns, null, null, null)?.use { rows ->
      while (rows.moveToNext() && found.size < MAX_ROWS) {
        val number = rows.getString(1) ?: continue
        found += ContactNumber(rows.getString(0).orEmpty(), Links.cleanNumber(number), rows.getInt(2) == Phone.TYPE_MOBILE)
      }
    } ?: throw ToolFailure("The contacts couldn't be read.")
    val exact = found.filter { it.name.equals(name.trim(), ignoreCase = true) }
    return (exact.ifEmpty { found }).distinctBy { it.name to it.number.takeLast(LAST_DIGITS_SAME_NUMBER) }
  }

  private companion object {
    const val MAX_ROWS = 50
    const val MAX_NAMES = 5
    const val LAST_DIGITS_SAME_NUMBER = 10
  }
}
