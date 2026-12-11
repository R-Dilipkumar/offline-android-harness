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
fun ModelsScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier) {
  val localModels by viewModel.localModels.collectAsStateWithLifecycle()
  val selectedPath by viewModel.selectedPath.collectAsStateWithLifecycle()
  val hasFileAccess by viewModel.hasFileAccess.collectAsStateWithLifecycle()
  val downloads by viewModel.downloads.collectAsStateWithLifecycle()
  val installedParts by viewModel.speechInstalled.collectAsStateWithLifecycle()
  val voiceId by viewModel.settings.voiceId.collectAsStateWithLifecycle()
  val listenId by viewModel.settings.listenId.collectAsStateWithLifecycle()
  val customSpeech by viewModel.customSpeech.collectAsStateWithLifecycle()
  val customMessage by viewModel.customSpeechMessage.collectAsStateWithLifecycle()
  val pickSpeechFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    if (uri != null) viewModel.addCustomSpeech(uri)
  }
  val partsInUse = setOf(
    SpeechCatalog.WAKE_WORD.id,
    SpeechCatalog.VOICE_DETECTOR.id,
    VoiceOptions.byId(voiceId).partId,
    ListenOptions.byId(listenId).partId,
  )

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
    ScreenHeader("Models")
    Column(
      Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      SectionTitle(
        "The brain",
        "The model that decides what to say. The phone can run only one at a time, because each one fills about " +
          "6 GB of memory, so you choose which. If you have just one, it's used by itself.",
      )
      SurfaceCard(padded = false) {
        localModels.forEachIndexed { index, model ->
          LocalModelRow(model, isChosen = model.path == selectedPath, divider = index > 0, onChoose = { viewModel.chooseModel(model.path) })
        }
        if (localModels.isEmpty()) {
          Text("There's no model on this phone yet. Add one using the steps below.", Modifier.padding(16.dp), fontSize = 14.sp, color = harness.ink2)
        }
      }

      TryAnotherCard(viewModel.pasteDirPath, hasFileAccess)

      SectionTitle("Download a brain", "Ready-made models from Hugging Face. You only need Wi-Fi or data for the download.")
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

      SectionTitle(
        "Voice parts",
        "Small models that let it hear and speak. They're separate from the brain. You only need the two \"always needed\" " +
          "parts plus the voice and listening model you chose in Settings.",
      )
      SpeechCatalog.all.forEach { part ->
        DownloadCard(
          name = part.displayName,
          description = part.description,
          sizeBytes = part.sizeBytes,
          state = downloads[part.id] ?: DownloadState.Idle,
          isDone = part.id in installedParts,
          doneLabel = if (part.id in partsInUse) "In use" else "Downloaded, not in use",
          inUse = part.id in partsInUse,
          onStart = { viewModel.startSpeechDownload(part) },
          onStop = { viewModel.stopSpeechDownload(part) },
        )
      }

      SectionTitle(
        "Your own voice models",
        "Add any sherpa-onnx voice or listening model: download its folder (for example a Piper voice), unpack it, " +
          "then pick the folder here. The app copies it in and works out what kind it is.",
      )
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          if (customSpeech.isEmpty()) {
            Text("None added yet.", style = MaterialTheme.typography.bodySmall, color = harness.ink2)
          }
          customSpeech.forEach { model ->
            val chosen = model.id == voiceId || model.id == listenId
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              Column(Modifier.weight(1f)) {
                Text(model.name, style = MaterialTheme.typography.bodyLarge)
                Text(model.kind.label, style = MaterialTheme.typography.bodySmall, color = harness.ink2)
              }
              if (chosen) {
                Pill("In use", harness.goodSoft, harness.good, dot = true)
              } else {
                OutlinedButton(onClick = {
                  if (model.kind.isVoice) viewModel.chooseVoice(model.id) else viewModel.chooseListen(model.id)
                }) { Text("Use") }
              }
              TextButton(onClick = { viewModel.removeCustomSpeech(model) }) { Text("Remove") }
            }
          }
          customMessage?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = harness.ink2) }
          Button(onClick = { pickSpeechFolder.launch(null) }) { Text("Add a model folder") }
          Text(
            "Works with: ${CustomSpeechModels.SUPPORTED}",
            style = MaterialTheme.typography.labelSmall,
            color = harness.ink2,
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
private fun TryAnotherCard(pasteDirPath: String, hasFileAccess: Boolean) {
  val context = LocalContext.current
  Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text("How to try another brain", style = MaterialTheme.typography.bodyLarge)
      Text("1. Get a .gguf file: download one below, or copy your own into this folder:\n$pasteDirPath")
      Text("2. Come back here. It shows up in the list above.")
      Text("3. Tap Use. Loading takes about 10 seconds, and your chat stays.")
      Text(
        "It has to be a Gemma 4 model, because the app talks to it in Gemma 4's format. Any other kind may give strange replies. " +
          "If a file crashes the app while loading, the app won't load it again by itself, so it can't get stuck.",
        style = MaterialTheme.typography.bodySmall,
      )
      if (!hasFileAccess) {
        Text(
          "To read your own files, the app needs All files access. It only uses this for that folder and, later, your Obsidian notes.",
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
            "${fileSize(state.doneBytes)} of ${fileSize(state.totalBytes)}. Keep the app open. If it stops, it carries on from here.",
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
