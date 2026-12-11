package io.github.rdilipkumar.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.agent.LogEntry
import io.github.rdilipkumar.companion.agent.LogKind
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

private const val MAX_SHOWN = 100

/** What the app ran and changed, newest first, so a change can be traced back and a setting put back. */
@Composable
internal fun ActionLogSection(viewModel: CompanionViewModel) {
  val entries by viewModel.actionLog.collectAsStateWithLifecycle()
  val scope = rememberCoroutineScope()
  var changesOnly by rememberSaveable { mutableStateOf(true) }
  var query by rememberSaveable { mutableStateOf("") }
  var puttingBack by remember { mutableStateOf<LogEntry?>(null) }
  var message by remember { mutableStateOf<String?>(null) }

  SectionTitle(
    "Log",
    "Every tool the model or you ran, every changing command through Shizuku, and every setting change with its value " +
      "before and after. It stays on this phone (the newest 2,000).",
  )
  SurfaceCard {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = changesOnly, onClick = { changesOnly = true }, label = { Text("Changes") })
        FilterChip(selected = !changesOnly, onClick = { changesOnly = false }, label = { Text("Everything") })
      }
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search, like brightness or wifi") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      message?.let { Text(it, fontSize = 13.sp, color = harness.ink2) }
      val words = query.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
      val shown = entries.asReversed()
        .filter { !changesOnly || it.changes }
        .filter { entry -> words.all { it in "${entry.name} ${entry.detail} ${entry.result}".lowercase() } }
        .take(MAX_SHOWN)
      if (shown.isEmpty()) Text("Nothing here yet.", fontSize = 13.sp, color = harness.ink2)
      shown.forEachIndexed { index, entry ->
        if (index > 0) HorizontalDivider(color = harness.line)
        LogRow(entry, onPutBack = { puttingBack = entry })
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
}

@Composable
private fun LogRow(entry: LogEntry, onPutBack: () -> Unit) {
  val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(entry.timeMs))
  Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(entry.name, Modifier.weight(1f), fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = harness.ink)
      Text(time, fontSize = 11.sp, color = harness.ink2)
    }
    val what = when (entry.kind) {
      LogKind.TOOL -> "Tool, from ${entry.source}" + if (entry.detail.isEmpty()) "" else ": ${entry.detail}"
      LogKind.COMMAND -> "Command: ${entry.detail}"
      LogKind.SETTING -> "Setting ${entry.namespace}: ${entry.before} → ${entry.after}"
    }
    Text(what, fontSize = 12.sp, color = harness.ink2)
    if (entry.kind != LogKind.SETTING) Text(entry.result.take(200), fontSize = 12.sp, color = harness.ink2, maxLines = 3)
    if (entry.kind == LogKind.SETTING && entry.changes && entry.before != null) {
      OutlinedButton(onClick = onPutBack) { Text("Put back to ${entry.before}") }
    }
  }
}
