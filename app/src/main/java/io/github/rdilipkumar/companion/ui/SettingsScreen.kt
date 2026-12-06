package io.github.rdilipkumar.companion.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.connectors.phone.ShizukuShell
import io.github.rdilipkumar.companion.connectors.phone.ShizukuState
import io.github.rdilipkumar.companion.voice.options.ListenOptions
import io.github.rdilipkumar.companion.voice.options.VoiceOptions

@Composable
fun SettingsScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier) {
  val voiceId by viewModel.settings.voiceId.collectAsStateWithLifecycle()
  val listenId by viewModel.settings.listenId.collectAsStateWithLifecycle()
  val pacingOn by viewModel.settings.pacingOn.collectAsStateWithLifecycle()
  val realSoundsOn by viewModel.settings.realSoundsOn.collectAsStateWithLifecycle()
  val installed by viewModel.speechInstalled.collectAsStateWithLifecycle()
  val connectorChoices by viewModel.settings.connectorChoices.collectAsStateWithLifecycle()
  val vaultUri by viewModel.settings.vaultUri.collectAsStateWithLifecycle()
  val screenControl by viewModel.screenControl.collectAsStateWithLifecycle()
  val panelOn by viewModel.settings.panelOn.collectAsStateWithLifecycle()
  val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val pickVault = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    uri?.let(viewModel::chooseVault)
  }
  val canMakeSounds = VoiceOptions.byId(voiceId).canMakeRealSounds

  LifecycleResumeEffect(Unit) {
    viewModel.refreshModels()
    viewModel.refreshShizuku()
    onPauseOrDispose {}
  }

  Column(
    modifier.verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text("Your choices stay saved. If it's listening when you change one, it restarts by itself, which takes a few seconds.")

    SectionTitle("Connectors", "What it can do on this phone. Switching one off takes its tools away.")
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(vertical = 8.dp)) {
        viewModel.connectors.all.forEach { connector ->
          SwitchRow(
            name = connector.title,
            description = connector.description,
            checked = connectorChoices[connector.id] ?: connector.onByDefault,
            enabled = true,
            onChange = { viewModel.setConnectorOn(connector.id, it) },
          )
        }
      }
    }

    SectionTitle(
      "Screen control",
      "Lets it read the screen and tap, type and scroll in other apps, and shows the floating panel. It's an Android accessibility service, and nothing it reads leaves the phone.",
    )
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(if (screenControl != null) "On" else "Off", style = MaterialTheme.typography.bodyLarge)
          if (screenControl == null) {
            Text(
              "If Android says the setting is restricted: tap App info, then the three dots at the top right, then Allow restricted settings, and try again.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilledTonalButton(onClick = { openScreenControlSettings(context) }) {
              Text(if (screenControl != null) "Turn off" else "Turn on")
            }
            if (screenControl == null) {
              FilledTonalButton(onClick = { openAppInfo(context) }) { Text("App info") }
            }
          }
        }
        SwitchRow(
          name = "Floating bubble",
          description = "A small bubble over other apps that opens a chat panel. Shows only while screen control is on, and never on the lock screen.",
          checked = panelOn,
          enabled = true,
          onChange = viewModel::setPanelOn,
        )
      }
    }

    SectionTitle(
      "Shizuku",
      "Lets Phone settings switch Wi-Fi, Do Not Disturb and more, and close apps, using Android's own shell commands. Shizuku is a separate free app.",
    )
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val (status, help) = when (shizuku) {
          ShizukuState.NOT_INSTALLED -> "Not installed" to "Install Shizuku from its GitHub page or Google Play, then start it with Wireless debugging."
          ShizukuState.NOT_RUNNING -> "Installed, not running" to "Shizuku stops when the phone restarts. Open it and start it again."
          ShizukuState.NEEDS_ALLOW -> "Running, Companion not allowed yet" to "Tap Allow Companion, then Allow in Shizuku's question."
          ShizukuState.READY -> "Ready" to "Phone settings can use it now."
        }
        Text(status, style = MaterialTheme.typography.bodyLarge)
        Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when (shizuku) {
          ShizukuState.NEEDS_ALLOW -> FilledTonalButton(onClick = viewModel::allowShizuku) { Text("Allow Companion") }
          ShizukuState.NOT_RUNNING -> FilledTonalButton(onClick = { openShizuku(context) }) { Text("Open Shizuku") }
          else -> Unit
        }
      }
    }

    SectionTitle("Notes folder", "Your Obsidian vault. Lists, notes, facts and the daily diary are kept there, and only that folder can be read.")
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = vaultUri?.let(viewModel::vaultLabel) ?: "No folder chosen yet",
          style = MaterialTheme.typography.bodyLarge,
        )
        FilledTonalButton(onClick = { pickVault.launch(null) }) {
          Text(if (vaultUri == null) "Choose vault folder" else "Choose another folder")
        }
      }
    }

    SectionTitle("Voice", "How the companion sounds when it talks.")
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(vertical = 8.dp)) {
        VoiceOptions.all.forEach { option ->
          OptionRow(
            name = option.name,
            description = option.description,
            selected = option.id == voiceId,
            missing = option.partId !in installed,
            onSelect = { viewModel.chooseVoice(option.id) },
          )
        }
      }
    }

    SectionTitle("Feeling", "How it shows emotion in its voice. You can use both together.")
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(vertical = 8.dp)) {
        SwitchRow(
          name = "Pauses and pacing",
          description = "Slower and softer with longer pauses when sad, quicker and brighter when excited. Works with every voice.",
          checked = pacingOn,
          enabled = true,
          onChange = viewModel::setPacing,
        )
        SwitchRow(
          name = "Real sounds",
          description = if (canMakeSounds) {
            "Lets it sigh, laugh and take a breath where it fits."
          } else {
            "Lets it sigh, laugh and take a breath. This voice can't make those sounds, so choose a Supertonic voice to use this."
          },
          checked = realSoundsOn && canMakeSounds,
          enabled = canMakeSounds,
          onChange = viewModel::setRealSounds,
        )
      }
    }

    SectionTitle("Listening", "The model that turns your speech into text.")
    Card(Modifier.fillMaxWidth()) {
      Column(Modifier.padding(vertical = 8.dp)) {
        ListenOptions.all.forEach { option ->
          OptionRow(
            name = option.name,
            description = option.description,
            selected = option.id == listenId,
            missing = option.partId !in installed,
            onSelect = { viewModel.chooseListen(option.id) },
          )
        }
      }
    }
  }
}

private fun openScreenControlSettings(context: Context) {
  context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
}

private fun openShizuku(context: Context) {
  context.packageManager.getLaunchIntentForPackage(ShizukuShell.SHIZUKU_PACKAGE)?.let(context::startActivity)
}

private fun openAppInfo(context: Context) {
  context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
}

@Composable
private fun SectionTitle(title: String, description: String) {
  Column(Modifier.padding(top = 8.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun OptionRow(name: String, description: String, selected: Boolean, missing: Boolean, onSelect: () -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    RadioButton(selected = selected, onClick = null, modifier = Modifier.padding(horizontal = 8.dp))
    Column(Modifier.weight(1f)) {
      Text(name, style = MaterialTheme.typography.bodyLarge)
      Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      if (missing) {
        Text(
          "Not on this phone yet. Get it in Models, under Voice parts.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

@Composable
private fun SwitchRow(name: String, description: String, checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
  Row(
    Modifier
      .fillMaxWidth()
      .clickable(enabled = enabled) { onChange(!checked) }
      .padding(horizontal = 16.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
      Text(name, style = MaterialTheme.typography.bodyLarge)
      Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
  }
}
