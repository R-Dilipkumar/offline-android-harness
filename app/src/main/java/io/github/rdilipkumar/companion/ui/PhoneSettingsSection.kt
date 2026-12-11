package io.github.rdilipkumar.companion.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.connectors.phone.PhoneSettingEntry
import java.io.IOException
import kotlinx.coroutines.launch

private const val MAX_SHOWN = 40

/** Every Android setting Shizuku can see, searchable, with a switch for on/off ones and an editor for the rest. */
@Composable
internal fun PhoneSettingsSection(viewModel: CompanionViewModel) {
  val scope = rememberCoroutineScope()
  var all by remember { mutableStateOf<List<PhoneSettingEntry>?>(null) }
  var problem by remember { mutableStateOf<String?>(null) }
  var message by remember { mutableStateOf<String?>(null) }
  var query by rememberSaveable { mutableStateOf("") }
  var editing by remember { mutableStateOf<PhoneSettingEntry?>(null) }

  fun load() = scope.launch {
    problem = null
    all = try {
      viewModel.readPhoneSettings()
    } catch (e: ToolFailure) {
      problem = e.message
      null
    } catch (e: IOException) {
      problem = e.message
      null
    }
  }

  fun change(entry: PhoneSettingEntry, value: String) = scope.launch {
    message = try {
      viewModel.writePhoneSetting(entry, value)
    } catch (e: ToolFailure) {
      e.message
    } catch (e: IOException) {
      e.message
    }
    load()
  }

  SectionTitle(
    "Phone settings",
    "Every Android setting this phone has (system, secure and global), read through Shizuku. Search one, flip a switch or " +
      "change its value. Changes apply at once, and the Shell safety rules still block the dangerous ones.",
  )
  SurfaceCard {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      val loaded = all
      if (loaded == null) {
        problem?.let { Text(it, fontSize = 13.sp, color = harness.heavy) }
        FilledTonalButton(onClick = { load() }) { Text("Load the phone's settings") }
        return@Column
      }
      OutlinedTextField(
        value = query,
        onValueChange = { query = it },
        label = { Text("Search ${loaded.size} settings, like animation or screen") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      message?.let { Text(it, fontSize = 13.sp, color = harness.ink2) }
      val found = PhoneSettingEntry.search(loaded, query, MAX_SHOWN)
      if (found.isEmpty()) Text("Nothing matches.", fontSize = 13.sp, color = harness.ink2)
      found.forEachIndexed { index, entry ->
        if (index > 0) HorizontalDivider(color = harness.line)
        Row(
          Modifier.fillMaxWidth().clickable { editing = entry }.padding(vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Column(Modifier.weight(1f)) {
            Text(entry.name, fontFamily = FontFamily.Monospace, fontSize = 13.sp, color = harness.ink)
            Text(
              "${entry.namespace} · ${entry.value.ifEmpty { "(empty)" }.take(60)}",
              fontSize = 12.sp,
              color = harness.ink2,
            )
          }
          if (entry.isSwitch) {
            Switch(checked = entry.value == "1", onCheckedChange = { on -> change(entry, if (on) "1" else "0") })
          }
        }
      }
      if (query.isBlank()) Text("Showing the first $MAX_SHOWN. Search to find others.", fontSize = 12.sp, color = harness.ink2)
    }
  }

  editing?.let { entry ->
    var value by remember(entry) { mutableStateOf(entry.value) }
    AlertDialog(
      onDismissRequest = { editing = null },
      title = { Text(entry.name) },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("In ${entry.namespace}. Now: ${entry.value.ifEmpty { "(empty)" }}", fontSize = 13.sp)
          OutlinedTextField(value, { value = it }, label = { Text("New value") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
      },
      confirmButton = {
        TextButton(onClick = {
          editing = null
          change(entry, value.trim())
        }) { Text("Change") }
      },
      dismissButton = { TextButton(onClick = { editing = null }) { Text("Cancel") } },
    )
  }
}
