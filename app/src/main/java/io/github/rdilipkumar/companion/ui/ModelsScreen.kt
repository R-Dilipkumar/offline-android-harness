package io.github.rdilipkumar.companion.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.TextButton
import io.github.rdilipkumar.companion.voice.options.CustomSpeechModels
import io.github.rdilipkumar.companion.voice.options.ListenOptions
import io.github.rdilipkumar.companion.voice.options.VoiceOptions
import android.content.Intent
import android.provider.Settings
import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.models.LocalModel
import io.github.rdilipkumar.companion.models.ModelCatalog
import io.github.rdilipkumar.companion.models.SpeechCatalog

@Composable
fun ModelsScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier, onBack: (() -> Unit)? = null) {
  val localModels by viewModel.localModels.collectAsStateWithLifecycle()
  val selectedPath by viewModel.selectedPath.collectAsStateWithLifecycle()
  val hasFileAccess by viewModel.hasFileAccess.collectAsStateWithLifecycle()
  val downloads by viewModel.downloads.collectAsStateWithLifecycle()
  val voiceId by viewModel.settings.voiceId.collectAsStateWithLifecycle()
  val pacingOn by viewModel.settings.pacingOn.collectAsStateWithLifecycle()
  val realSoundsOn by viewModel.settings.realSoundsOn.collectAsStateWithLifecycle()
  val canMakeSounds = VoiceOptions.byId(voiceId).canMakeRealSounds

  // You may have just pasted a file or allowed file access in another app.
  LifecycleResumeEffect(Unit) {
    viewModel.refreshModels()
    onPauseOrDispose {}
  }

  // A download only runs while the app is open, so don't let the screen sleep during one.
  val view = LocalView.current
  val downloading = downloads.values.any { it is DownloadState.Running || it is DownloadState.Checking }
  DisposableEffect(downloading) {
    view.keepScreenOn = downloading
    onDispose { view.keepScreenOn = false }
  }

  Column(modifier.verticalScroll(rememberScrollState())) {
    ScreenHeader("Models", onBack = onBack)
    Column(
      Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SectionTitle(
        "The brain",
        "One runs at a time.",
      )
      SurfaceCard(padded = false) {
        localModels.forEachIndexed { index, model ->
          LocalModelRow(model, isChosen = model.path == selectedPath, divider = index > 0, onChoose = { viewModel.chooseModel(model.path) })
        }
        if (localModels.isEmpty()) {
          Text("There's no model on this phone yet. Add one using the steps below.", Modifier.padding(16.dp), fontSize = 14.sp, color = harness.ink2)
        }
      }

      TryAnotherCard(viewModel, viewModel.pasteDirPath, hasFileAccess)

      SectionTitle("Download the model", "Runs offline after the download.")
      ModelCatalog.models.forEach { model ->
        DownloadCard(
          name = model.displayName,
          description = model.note,
          sizeBytes = model.sizeBytes,
          state = downloads[model.id] ?: DownloadState.Idle,
          isDone = viewModel.isDownloaded(model),
          onStart = { viewModel.startDownload(model) },
          onStop = { viewModel.stopDownload(model) },
        )
      }

      SpeechSlotsSection(viewModel)

      SectionTitle("Feeling")
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(vertical = 8.dp)) {
          SwitchRow(
            name = "Pauses and pacing",
            description = "Voice follows the mood.",
            checked = pacingOn,
            enabled = true,
            onChange = viewModel::setPacing,
          )
          SwitchRow(
            name = "Real sounds",
            description = if (canMakeSounds) "Sighs and laughs." else "Sighs and laughs. Needs a Supertonic voice.",
            checked = realSoundsOn && canMakeSounds,
            enabled = canMakeSounds,
            onChange = viewModel::setRealSounds,
          )
        }
      }
    }
  }
}

@Composable
private fun LocalModelRow(model: LocalModel, isChosen: Boolean, divider: Boolean, onChoose: () -> Unit) {
  ListRow(
    title = ModelCatalog.friendlyName(model.name),
    subtitle = ModelCatalog.describe(model.name) + "\n${model.name}, ${fileSize(model.sizeBytes)}",
    leading = { Tile(icon = HarnessIcons.Models, bg = if (isChosen) harness.accentSoft else harness.free, fg = if (isChosen) harness.accent else harness.ink2) },
    divider = divider,
  ) {
    if (isChosen) {
      Pill("In use", harness.goodSoft, harness.good, dot = true)
    } else {
      OutlinedButton(onClick = onChoose, modifier = Modifier.height(40.dp), shape = RoundedCornerShape(20.dp)) { Text("Use") }
    }
  }
}

@Composable
private fun TryAnotherCard(viewModel: CompanionViewModel, pasteDirPath: String, hasFileAccess: Boolean) {
  val context = LocalContext.current
  val message by viewModel.brainFileMessage.collectAsStateWithLifecycle()
  val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::addBrainFile) }
  Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("Add your own model", style = MaterialTheme.typography.bodyLarge)
      Button(onClick = { pickFile.launch(arrayOf("*/*")) }) { Text("Add a model file (.gguf)") }
      message?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
      Text("Or copy a .gguf into $pasteDirPath.")
      Text(
        "Any GGUF chat model. Gemma 4 works best.",
        style = MaterialTheme.typography.bodySmall,
      )
      if (!hasFileAccess) {
        Text(
          "Copying files in needs All files access.",
          style = MaterialTheme.typography.bodySmall,
        )
        Button(
          onClick = {
            context.startActivity(
              Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:${context.packageName}".toUri()),
            )
          },
        ) { Text("Allow file access") }
      }
    }
  }
}

@Composable
private fun DownloadCard(
  name: String,
  description: String,
  sizeBytes: Long,
  state: DownloadState,
  isDone: Boolean,
  doneLabel: String = "On this phone",
  inUse: Boolean = true,
  onStart: () -> Unit,
  onStop: () -> Unit,
) {
  Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(name, style = MaterialTheme.typography.bodyLarge)
      Text(description, style = MaterialTheme.typography.bodySmall)
      when {
        state is DownloadState.Running -> {
          ProgressLine(state.doneBytes.toFloat() / state.totalBytes)
          Text(
            "${fileSize(state.doneBytes)} of ${fileSize(state.totalBytes)}. Keep the app open.",
            style = MaterialTheme.typography.labelSmall,
          )
          OutlinedButton(onClick = onStop) { Text("Stop") }
        }
        state is DownloadState.Checking -> {
          ProgressLine(null)
          Text("Checking and unpacking…", style = MaterialTheme.typography.labelSmall)
        }
        isDone -> if (inUse) {
          Pill(doneLabel, harness.goodSoft, harness.good, dot = true)
        } else {
          Pill(doneLabel, harness.free, harness.ink2)
        }
        else -> {
          if (state is DownloadState.Failed) {
            Text(state.message, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
          }
          Button(onClick = onStart) { Text("Download (${fileSize(sizeBytes)})") }
        }
      }
    }
  }
}

@Composable
private fun fileSize(bytes: Long): String = Formatter.formatFileSize(LocalContext.current, bytes)
