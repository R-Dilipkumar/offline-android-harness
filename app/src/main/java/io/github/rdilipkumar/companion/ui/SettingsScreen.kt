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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.BuildConfig
import io.github.rdilipkumar.companion.agent.AgentPrompts
import io.github.rdilipkumar.companion.connectors.phone.ShizukuShell
import java.util.Locale
import kotlin.math.roundToInt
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
  val shizukuRefused by viewModel.shizukuRefused.collectAsStateWithLifecycle()
  val askFirst by viewModel.settings.askFirst.collectAsStateWithLifecycle()
  val showTouches by viewModel.settings.showTouches.collectAsStateWithLifecycle()
  val keepReady by viewModel.settings.keepModelReady.collectAsStateWithLifecycle()
  var showInstructions by rememberSaveable { mutableStateOf(false) }
  val developerUnlocked by viewModel.settings.developerUnlocked.collectAsStateWithLifecycle()
  val customInstructions by viewModel.settings.customInstructions.collectAsStateWithLifecycle()
  val temperature by viewModel.settings.temperature.collectAsStateWithLifecycle()
  val maxSteps by viewModel.settings.maxToolSteps.collectAsStateWithLifecycle()
  var aboutTaps by rememberSaveable { mutableIntStateOf(0) }
  var instructionsDraft by rememberSaveable(customInstructions) { mutableStateOf(customInstructions ?: AgentPrompts.TOOL_INSTRUCTIONS) }
  var instructionsSaved by rememberSaveable { mutableStateOf(false) }
  var confirmReset by rememberSaveable { mutableStateOf(false) }
  var temperatureDraft by remember(temperature) { mutableFloatStateOf(temperature) }
  var stepsDraft by remember(maxSteps) { mutableIntStateOf(maxSteps) }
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

  val themeId by viewModel.settings.themeId.collectAsStateWithLifecycle()
  Column(modifier.verticalScroll(rememberScrollState())) {
    ScreenHeader("Settings")
    Column(
      Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        "Your choices stay saved. If it's listening when you change one, it restarts by itself, which takes a few seconds.",
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = harness.ink2,
      )

      SectionTitle("Appearance", "Light and dark come from the App Control design.")
      Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          ThemeChoice.entries.forEach { choice ->
            val on = ThemeChoice.byId(themeId) == choice
            Box(
              Modifier.weight(1f).height(44.dp).clip(RoundedCornerShape(22.dp))
                .background(if (on) harness.ink else harness.surface)
                .border(1.dp, if (on) harness.ink else harness.line, RoundedCornerShape(22.dp))
                .selectable(selected = on, role = Role.RadioButton) { viewModel.settings.setThemeId(choice.id) },
              contentAlignment = Alignment.Center,
            ) {
              Text(choice.label, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = if (on) harness.bg else harness.ink)
            }
          }
        }
      }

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

      SectionTitle("Safety and openness", "How much it asks, and what you can see of it.")
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
          SwitchRow(
            name = "Ask before risky actions",
            description = "Asks before deleting, uninstalling, sending, paying, calling, raw taps and unknown shell commands. " +
              "Turn it off to let it act right away when you ask; every action still shows under the reply, and turning " +
              "off USB debugging, lock screen changes and factory reset never run.",
            checked = askFirst,
            enabled = true,
            onChange = viewModel.settings::setAskFirst,
          )
          SwitchRow(
            name = "Show where it touches",
            description = "Draws a fading ring wherever it taps or types in another app. Needs screen control.",
            checked = showTouches,
            enabled = true,
            onChange = viewModel.settings::setShowTouches,
          )
        }
      }

      SectionTitle("Speed")
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
          SwitchRow(
            name = "Keep the model ready (power feature)",
            description = "Off by default. Phones like Xiaomi close or slow down the app soon after you switch to another " +
              "app, so it has to load the model again (about 10 seconds). With this on, it stays loaded and answers at once, " +
              "with a notification showing. It keeps the model's memory in use (about 6 GB with E4B, less with E2B).",
            checked = keepReady,
            enabled = true,
            onChange = viewModel::setKeepModelReady,
          )
        }
      }

      SectionTitle("What the model is told", "Sent to the model before every request: its instructions and the tools that are on. Nothing else is hidden.")
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          FilledTonalButton(onClick = { showInstructions = !showInstructions }) {
            Text(if (showInstructions) "Hide" else "Show")
          }
          if (showInstructions) {
            SelectionContainer {
              Text(viewModel.instructions(), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
            }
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
        "Gives Phone settings and Shell the same access as adb, with no root: they switch Wi-Fi, Do Not Disturb and more, close apps and run shell commands. Shizuku is a separate free app.",
      )
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          val (status, help) = when (shizuku) {
            ShizukuState.NOT_INSTALLED -> "Not installed" to "Install Shizuku from its GitHub page or Google Play, then start it with Wireless debugging. On Android 17, use a Shizuku fork such as thedjchi's."
            ShizukuState.NOT_RUNNING -> "Installed, not running" to "Shizuku stops when the phone restarts. Open it and start it again."
            ShizukuState.NEEDS_ALLOW -> "Running, Harness not allowed yet" to "Tap Allow Harness, then Allow in Shizuku's question."
            ShizukuState.READY -> "Ready" to "Phone settings and Shell can use it now."
          }
          Text(status, style = MaterialTheme.typography.bodyLarge)
          Text(help, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          if (shizukuRefused && shizuku == ShizukuState.NEEDS_ALLOW) {
            Text(
              "Shizuku didn't allow Harness. Open Shizuku, find Harness in its list of apps, and allow it there.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          }
          when (shizuku) {
            ShizukuState.NEEDS_ALLOW -> FilledTonalButton(onClick = viewModel::allowShizuku) { Text("Allow Harness") }
            ShizukuState.NOT_RUNNING -> FilledTonalButton(onClick = { openShizuku(context) }) { Text("Open Shizuku") }
            else -> Unit
          }
        }
      }

      SectionTitle("Notes folder (optional)", "Choose your Obsidian vault to keep lists, notes, facts and the daily diary there. Without one, they're plain text files in the app's own Memory folder.")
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

      SectionTitle("Reset to default", "Puts every setting back as it was when you installed the app. Your notes folder and models stay.")
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
          FilledTonalButton(onClick = { confirmReset = true }) { Text("Reset all settings") }
        }
      }
      if (confirmReset) {
        AlertDialog(
          onDismissRequest = { confirmReset = false },
          title = { Text("Reset all settings?") },
          text = { Text("Switches, voice choices and developer settings, including edited instructions, go back to how they were at install. This can't be undone.") },
          confirmButton = {
            TextButton(onClick = {
              confirmReset = false
              viewModel.resetSettings()
              aboutTaps = 0
            }) { Text("Reset") }
          },
          dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
      }

      SectionTitle("About", "It runs only on this phone. The only internet use is downloading a model you pick.")
      Card(
        Modifier.fillMaxWidth().clickable(enabled = !developerUnlocked) {
          aboutTaps += 1
          if (aboutTaps >= DEVELOPER_TAPS) viewModel.settings.setDeveloperUnlocked(true)
        },
      ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text("Offline Android Harness ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
          if (!developerUnlocked && aboutTaps >= DEVELOPER_HINT_TAPS) {
            Text("${DEVELOPER_TAPS - aboutTaps} more taps to unlock developer settings.", style = MaterialTheme.typography.bodySmall)
          }
        }
      }

      if (developerUnlocked) {
        SectionTitle(
          "Developer settings",
          "For people who know what they're changing. A wrong edit can make it stop using its tools; Reset to default puts the original back.",
        )
        Card(Modifier.fillMaxWidth()) {
          Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Instructions, used whenever tools are on", style = MaterialTheme.typography.titleSmall)
            OutlinedTextField(
              value = instructionsDraft,
              onValueChange = {
                instructionsDraft = it
                instructionsSaved = false
              },
              modifier = Modifier.fillMaxWidth(),
              textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
              minLines = 6,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
              FilledTonalButton(onClick = {
                viewModel.saveInstructions(instructionsDraft)
                instructionsSaved = true
              }) { Text("Save") }
              FilledTonalButton(onClick = {
                viewModel.resetInstructions()
                instructionsDraft = AgentPrompts.TOOL_INSTRUCTIONS
                instructionsSaved = true
              }) { Text("Reset to default") }
            }
            if (instructionsSaved) {
              Text("Saved. The next request uses these instructions.", style = MaterialTheme.typography.bodySmall)
            }
            Text(
              "Temperature: ${String.format(Locale.ROOT, "%.1f", temperatureDraft)} (lower is steadier, higher is more varied)",
              style = MaterialTheme.typography.bodyMedium,
            )
            Slider(
              value = temperatureDraft,
              onValueChange = { temperatureDraft = (it * 10).roundToInt() / 10f },
              onValueChangeFinished = { viewModel.settings.setTemperature(temperatureDraft) },
              valueRange = 0f..1.5f,
              steps = 14,
            )
            Text("Most tool steps per request: $stepsDraft", style = MaterialTheme.typography.bodyMedium)
            Slider(
              value = stepsDraft.toFloat(),
              onValueChange = { stepsDraft = it.roundToInt() },
              onValueChangeFinished = { viewModel.settings.setMaxToolSteps(stepsDraft) },
              valueRange = 1f..20f,
              steps = 18,
            )
            FilledTonalButton(onClick = {
              viewModel.settings.setDeveloperUnlocked(false)
              aboutTaps = 0
            }) { Text("Hide developer settings") }
          }
        }
      }
    }
  }
}

private const val DEVELOPER_TAPS = 7
private const val DEVELOPER_HINT_TAPS = 3

internal fun openScreenControlSettings(context: Context) {
  context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
}

internal fun openShizuku(context: Context) {
  context.packageManager.getLaunchIntentForPackage(ShizukuShell.SHIZUKU_PACKAGE)?.let(context::startActivity)
}

private fun openAppInfo(context: Context) {
  context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)))
}

@Composable
internal fun SectionTitle(title: String, description: String = "") {
  Column(Modifier.padding(top = 10.dp, start = 4.dp, end = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = harness.ink)
    if (description.isNotEmpty()) Text(description, fontSize = 13.sp, lineHeight = 18.sp, color = harness.ink2)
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
      .padding(horizontal = 16.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = harness.ink)
      Text(description, fontSize = 12.sp, lineHeight = 17.sp, color = harness.ink2)
    }
    Switch(checked = checked, enabled = enabled, onCheckedChange = onChange)
  }
}
