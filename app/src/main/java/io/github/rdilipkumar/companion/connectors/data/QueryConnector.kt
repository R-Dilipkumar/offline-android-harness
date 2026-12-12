package io.github.rdilipkumar.companion.connectors.data

import android.content.Context
import android.net.Uri
import io.github.rdilipkumar.companion.agent.tools.Connector
import io.github.rdilipkumar.companion.agent.tools.OutsideText
import io.github.rdilipkumar.companion.agent.tools.ParamType
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolParam
import io.github.rdilipkumar.companion.agent.tools.ToolSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object QueryTools {
  const val MAX_ROWS = 20L
  const val MAX_CHARS = 1500

  val query = ToolSpec(
    name = "query",
    description = "Reads rows from Android's own data or an app's shared data (a content:// address). Android's own: " +
      "contacts by name content://com.android.contacts/data/phones/filter/NAME (columns display_name,data1 = the number); " +
      "calendar events content://com.android.calendar/events (title,dtstart). Other apps' addresses come from explore_app. One row with one column gives back just the value.",
    params = listOf(
      ToolParam("uri", ParamType.TEXT, "The content:// address."),
      ToolParam("columns", ParamType.TEXT_LIST, "The columns to give back, like display_name and data1.", required = false),
      ToolParam("limit", ParamType.WHOLE_NUMBER, "At most this many rows, ${MAX_ROWS} if not said.", required = false),
      ToolParam(
        "one",
        ParamType.YES_NO,
        "true when exactly one match is wanted, like one person: gives back its last column alone, or fails naming the matches.",
        required = false,
      ),
    ),
    risk = Risk.READ,
    bringsOutsideText = OutsideText.KEPT,
  )

  // A workflow passes a one-column answer on as a plain value, like a number into dial.
  fun render(columns: List<String>, rows: List<List<String?>>): String {
    if (rows.size == 1 && columns.size == 1) return rows.single().single().orEmpty()
    return rows.joinToString("\n") { row -> columns.zip(row).joinToString("; ") { (column, value) -> "$column=${value.orEmpty()}" } }
      .let { if (it.length > MAX_CHARS) it.take(MAX_CHARS) + "\n… cut; ask for fewer rows or columns." else it }
  }

  /** [rows] must be one thing: rows that share their first column (one person with the same number twice) count as one. */
  fun single(columns: List<String>, rows: List<List<String?>>): String {
    val things = rows.distinctBy { it.firstOrNull() }
    if (things.size > 1) {
      throw ToolFailure("Several match: ${things.take(MAX_NAMES).joinToString { it.firstOrNull().orEmpty() }}. Ask the user which one.")
    }
    return things.single().lastOrNull().orEmpty().ifEmpty { throw ToolFailure("The match has no ${columns.lastOrNull() ?: "value"}.") }
  }

  /** A name put in a filter address can hold / or ?, which would change the address; encode it. */
  fun encodedFilter(address: String): String {
    val at = address.indexOf("/filter/")
    if (at < 0) return address
    val start = at + "/filter/".length
    return address.substring(0, start) + Uri.encode(Uri.decode(address.substring(start)))
  }

  private const val MAX_NAMES = 5
}

class QueryConnector(private val context: Context) : Connector {
  override val id = "data"
  override val title = "Android data"
  override val description =
    "Reads Android's own data (contacts, calendar) and data other apps share, so actions can look things up, " +
      "like a contact's number. Contacts need Contacts access, the calendar needs Calendar access."
  override val onByDefault = true

  override val tools = listOf(Tool(QueryTools.query) { query(it) })

  private suspend fun query(arguments: ToolArguments): String = withContext(Dispatchers.IO) {
    val address = arguments.text("uri")
    if (!address.startsWith("content://")) throw ToolInputException("uri must start with content://, got \"$address\"")
    val uri = Uri.parse(QueryTools.encodedFilter(address))
    if (uri.authority.orEmpty().startsWith(context.packageName)) throw ToolInputException("This app's own data can't be read this way.")
    val wanted = arguments.textListOrEmpty("columns").ifEmpty { null }
    val limit = (arguments.wholeNumberOrNull("limit") ?: QueryTools.MAX_ROWS).coerceIn(1, QueryTools.MAX_ROWS).toInt()
    try {
      context.contentResolver.query(uri, wanted?.toTypedArray(), null, null, null)?.use { cursor ->
        val columns = cursor.columnNames.toList()
        val rows = buildList {
          while (size < limit && cursor.moveToNext()) {
            add(columns.indices.map { index -> if (cursor.getType(index) == android.database.Cursor.FIELD_TYPE_BLOB) "(binary)" else cursor.getString(index) })
          }
        }
        val distinct = rows.distinct()
        if (distinct.isEmpty()) throw ToolFailure("Nothing found at $address.")
        if (arguments.yesNoOrNull("one") == true) QueryTools.single(columns, distinct) else QueryTools.render(columns, distinct)
      } ?: throw ToolFailure("Nothing answers at $address.")
    } catch (e: SecurityException) {
      throw ToolFailure(
        "This app isn't allowed to read $address. Contacts and Calendar need the user's OK once, in the Actions tab under What it can reach.",
        e,
      )
    } catch (e: IllegalArgumentException) {
      throw ToolInputException("$address didn't take that: ${e.message}")
    }
  }
}
