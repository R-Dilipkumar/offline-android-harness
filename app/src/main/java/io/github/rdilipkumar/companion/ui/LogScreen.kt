package io.github.rdilipkumar.companion.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.agent.LogEntry
import io.github.rdilipkumar.companion.agent.LogKind
import io.github.rdilipkumar.companion.agent.LogOutcome
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private const val REQUESTS_SHOWN = 60
private const val FLAT_SHOWN = 200
private const val SHORT_CHARS = 160

private enum class LogView(val label: String) { CHATS("By chat"), CHANGES("Changes"), PROBLEMS("Problems") }

/**
 * Everything the app did, kept on this phone: each request in each chat, every tool call it made with what the tool
 * was given and gave back, and every command, setting and other change those calls caused, with before and after.
 */
@Composable
fun LogScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier) {
  val entries by viewModel.actionLog.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  var view by rememberSaveable { mutableStateOf(LogView.CHATS) }
  var query by rememberSaveable { mutableStateOf("") }
  var puttingBack by remember { mutableStateOf<LogEntry?>(null) }
  var confirmClear by remember { mutableStateOf(false) }
  var message by remember { mutableStateOf<String?>(null) }
  val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
    uri?.let { message = viewModel.exportLog(it) }
  }

  val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
  fun matches(entry: LogEntry) = words.all { it in searchText(entry) }
  val children = remember(entries) { entries.filter { it.parentId != null }.groupBy { it.parentId } }
  val calls = remember(entries) { entries.filter { it.kind == LogKind.TOOL && it.requestId != null && it.parentId == null }.groupBy { it.requestId } }

  Column(modifier) {
    ScreenHeader("Log") {
      TextButton(onClick = { export.launch("rodeai-log.txt") }) { Text("Save") }
      TextButton(onClick = { confirmClear = true }) { Text("Clear") }
    }
    LazyColumn(
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            "Every request, every tool the model or you ran with what it was given and what it gave back, and every " +
              "command, setting and file or note it changed, with before and after. It stays on this phone (the newest " +
              "3,000 entries). Tap an entry for all of it.",
            fontSize = 13.sp,
            lineHeight = 18.sp,
            color = harness.ink2,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LogView.entries.forEach { option ->
              FilterChip(selected = view == option, onClick = { view = option }, label = { Text(option.label) })
            }
          }
          OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            label = { Text("Search, like brightness, wifi or a note's name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
          )
          message?.let { Text(it, fontSize = 13.sp, color = harness.ink2) }
        }
      }
      when (view) {
        LogView.CHATS -> {
          val requests = entries.asReversed().filter { it.kind == LogKind.REQUEST }.filter { request ->
            matches(request) || calls[request.id].orEmpty().any { call -> matches(call) || children[call.id].orEmpty().any(::matches) }
          }.take(REQUESTS_SHOWN)
          val loose = entries.asReversed().filter { it.kind == LogKind.TOOL && it.requestId == null && it.parentId == null }
            .filter { matches(it) || children[it.id].orEmpty().any(::matches) }.take(REQUESTS_SHOWN)
          if (requests.isEmpty() && loose.isEmpty()) item { Empty() }
          var lastChat: String? = null
          requests.forEach { request ->
            if (request.chatId != lastChat) {
              lastChat = request.chatId
              item(key = "chat-${request.chatId}-${request.id}") { Eyebrow("Chat started ${request.chatId ?: "earlier"}") }
            }
            item(key = request.id) { RequestCard(request, calls[request.id].orEmpty(), children) { puttingBack = it } }
          }
          if (loose.isNotEmpty()) {
            item { Eyebrow("Run outside a chat (Try it, Memory screen, put back)") }
            items(loose) { call ->
              SurfaceCard { CallRow(call, children[call.id].orEmpty()) { puttingBack = it } }
            }
          }
        }
        LogView.CHANGES -> {
          val changes = entries.asReversed()
            .filter { it.kind == LogKind.SETTING || it.kind == LogKind.CHANGE || it.kind == LogKind.COMMAND }
            .filter(::matches).take(FLAT_SHOWN)
          if (changes.isEmpty()) item { Empty() }
          items(changes) { entry ->
            SurfaceCard { ChildRow(entry, showCause = entries) { puttingBack = it } }
          }
        }
        LogView.PROBLEMS -> {
          val problems = entries.asReversed()
            .filter { it.outcome == LogOutcome.FAILED || it.outcome == LogOutcome.REFUSED }
            .filter(::matches).take(FLAT_SHOWN)
          if (problems.isEmpty()) item { Empty() }
          items(problems) { entry ->
            SurfaceCard {
              if (entry.kind == LogKind.TOOL) CallRow(entry, children[entry.id].orEmpty()) { puttingBack = it }
              else ChildRow(entry, showCause = entries) { puttingBack = it }
            }
          }
        }
      }
    }
  }

  puttingBack?.let { entry ->
    AlertDialog(
      onDismissRequest = { puttingBack = null },
      title = { Text("Put ${entry.key} back?") },
      text = { Text("It goes from ${entry.after} back to ${entry.before}, as it was before this change. That's logged too.") },
      confirmButton = {
        TextButton(onClick = {
          puttingBack = null
          scope.launch { message = viewModel.putBack(entry) }
        }) { Text("Put back") }
      },
      dismissButton = { TextButton(onClick = { puttingBack = null }) { Text("Cancel") } },
    )
  }
  if (confirmClear) {
    AlertDialog(
      onDismissRequest = { confirmClear = false },
      title = { Text("Clear the log?") },
      text = { Text("Every entry is deleted from this phone for good, and settings can't be put back from it any more. Save it first if you want a copy.") },
      confirmButton = {
        TextButton(onClick = {
          confirmClear = false
          viewModel.clearLog()
          message = "The log is cleared."
        }) { Text("Clear") }
      },
      dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun Empty() = Text("Nothing here yet.", fontSize = 13.sp, color = harness.ink2)

@Composable
private fun RequestCard(request: LogEntry, calls: List<LogEntry>, children: Map<Long?, List<LogEntry>>, onPutBack: (LogEntry) -> Unit) {
  var open by rememberSaveable(request.id) { mutableStateOf(false) }
  SurfaceCard {
    Column(Modifier.fillMaxWidth().clickable { open = !open }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          "${if (request.source == "voice") "You said" else "You asked"}: ${request.detail}",
          Modifier.weight(1f),
          fontSize = 14.sp,
          fontWeight = FontWeight.SemiBold,
          color = harness.ink,
        )
        Text(timeOf(request), fontSize = 11.sp, color = harness.ink2)
      }
      val summary = listOfNotNull(
        "${calls.size} tool call${if (calls.size == 1) "" else "s"}",
        request.durationMs?.let { "%.1f s".format(it / 1000.0) },
        request.outcome?.let(::outcomeWords),
      ).joinToString(" · ")
      Text(summary, fontSize = 12.sp, color = harness.ink2)
      if (request.result.isNotEmpty()) {
        Text("Reply: ${if (open) request.result else request.result.take(SHORT_CHARS)}", fontSize = 13.sp, color = harness.ink2)
      }
    }
    calls.forEach { call ->
      HorizontalDivider(color = harness.line)
      CallRow(call, children[call.id].orEmpty(), onPutBack)
    }
  }
}

@Composable
private fun CallRow(call: LogEntry, children: List<LogEntry>, onPutBack: (LogEntry) -> Unit) {
  var open by rememberSaveable(call.id) { mutableStateOf(false) }
  Column(Modifier.fillMaxWidth().clickable { open = !open }, verticalArrangement = Arrangement.spacedBy(3.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(call.name, Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = harness.ink)
      Text(listOfNotNull(call.outcome?.let(::outcomeWords), timeOf(call)).joinToString(" · "), fontSize = 11.sp, color = harness.ink2)
    }
    if (call.detail.isNotEmpty()) Labelled("Given", call.detail, open)
    call.approval?.let { Labelled("Asked", it, open) }
    Labelled("Got back", call.result.ifEmpty { "nothing" }, open)
    if (open) {
      Text(
        listOfNotNull("from ${call.source}", call.durationMs?.let { "took $it ms" }, "#${call.id}").joinToString(" · "),
        fontSize = 11.sp,
        color = harness.ink2,
      )
    }
  }
  children.forEach { child ->
    Column(Modifier.padding(start = 14.dp)) { ChildRow(child, showCause = null, onPutBack = onPutBack) }
  }
}

/** A command, setting or other change; with [showCause], the tool call behind it too. */
@Composable
private fun ChildRow(entry: LogEntry, showCause: List<LogEntry>?, onPutBack: (LogEntry) -> Unit) {
  var open by rememberSaveable(entry.id, entry.timeMs) { mutableStateOf(false) }
  Column(Modifier.fillMaxWidth().clickable { open = !open }.padding(vertical = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    val title = when (entry.kind) {
      LogKind.COMMAND -> "Ran: ${entry.detail}"
      LogKind.SETTING -> "Setting ${entry.namespace} ${entry.key}"
      LogKind.CHANGE -> "Changed ${entry.detail}"
      LogKind.TOOL -> "Tool ${entry.name}"
      LogKind.REQUEST -> "Request: ${entry.detail}"
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(title, Modifier.weight(1f), fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = harness.ink)
      Text(timeOf(entry), fontSize = 11.sp, color = harness.ink2)
    }
    if (entry.before != null || entry.after != null) {
      Labelled("Before", entry.before ?: "nothing", open)
      Labelled("After", entry.after ?: "nothing", open)
    } else if (entry.result.isNotEmpty()) {
      Labelled("Result", entry.result, open)
    }
    showCause?.let { all ->
      val cause = all.firstOrNull { it.id == entry.parentId }
      val request = all.firstOrNull { it.id == (cause?.requestId ?: entry.requestId) && it.kind == LogKind.REQUEST }
      val why = listOfNotNull(cause?.let { "by ${it.name}" }, request?.let { "for \"${it.detail.take(SHORT_CHARS)}\"" }, "from ${entry.source}")
      Text(why.joinToString(" "), fontSize = 11.sp, color = harness.ink2)
    }
    if (entry.kind == LogKind.SETTING && entry.changes && entry.before != null) {
      OutlinedButton(onClick = { onPutBack(entry) }) { Text("Put back to ${entry.before}") }
    }
  }
}

@Composable
private fun Labelled(label: String, text: String, open: Boolean) {
  if (open) {
    SelectionContainer {
      Text("$label: $text", fontSize = 12.sp, lineHeight = 16.sp, fontFamily = FontFamily.Monospace, color = harness.ink2)
    }
  } else {
    Text("$label: ${text.replace('\n', ' ').take(SHORT_CHARS)}", fontSize = 12.sp, color = harness.ink2, maxLines = 2)
  }
}

private fun outcomeWords(outcome: LogOutcome): String = when (outcome) {
  LogOutcome.DONE -> "done"
  LogOutcome.FAILED -> "failed"
  LogOutcome.REFUSED -> "didn't run"
  LogOutcome.STOPPED -> "stopped"
}

private fun timeOf(entry: LogEntry): String =
  DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM).format(Date(entry.timeMs))

private fun searchText(entry: LogEntry): String =
  listOfNotNull(entry.name, entry.detail, entry.result, entry.before, entry.after, entry.key, entry.approval).joinToString(" ").lowercase()
