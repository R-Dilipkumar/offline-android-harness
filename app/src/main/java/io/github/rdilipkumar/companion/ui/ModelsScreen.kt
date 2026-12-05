package io.github.rdilipkumar.companion.ui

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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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

  Column(
    modifier.verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    SectionTitle(
      "The brain",
      "The model that decides what to say. The phone can run only one at a time, because each one fills about " +
        "6 GB of memory, so you choose which. If you have just one, it's used by itself.",
    )
    localModels.forEach { model ->
      LocalModelCard(model, isChosen = model.path == selectedPath, onChoose = { viewModel.chooseModel(model.path) })
    }
    if (localModels.isEmpty()) {
      Text("There's no model on this phone yet. Add one using the steps below.")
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
        onStart = { viewModel.startSpeechDownload(part) },
        onStop = { viewModel.stopSpeechDownload(part) },
      )
    }
  }
}

@Composable
private fun SectionTitle(title: String, description: String) {
  Column(Modifier.padding(top = 8.dp)) {
    Text(title, style = MaterialTheme.typography.titleMedium)
    Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun LocalModelCard(model: LocalModel, isChosen: Boolean, onChoose: () -> Unit) {
  Card(Modifier.fillMaxWidth()) {
    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(ModelCatalog.friendlyName(model.name), style = MaterialTheme.typography.bodyLarge)
        Text(ModelCatalog.describe(model.name), style = MaterialTheme.typography.bodySmall)
        Text("${model.name}, ${fileSize(model.sizeBytes)}", style = MaterialTheme.typography.labelSmall)
      }
      if (isChosen) {
        Text("In use", style = MaterialTheme.typography.labelLarge)
      } else {
        OutlinedButton(onClick = onChoose) { Text("Use") }
      }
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
  onStart: () -> Unit,
  onStop: () -> Unit,
) {
  Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(name, style = MaterialTheme.typography.bodyLarge)
      Text(description, style = MaterialTheme.typography.bodySmall)
      when {
        state is DownloadState.Running -> {
          LinearProgressIndicator(
            progress = { state.doneBytes.toFloat() / state.totalBytes },
            modifier = Modifier.fillMaxWidth(),
          )
          Text(
            "${fileSize(state.doneBytes)} of ${fileSize(state.totalBytes)}. Keep the app open. If it stops, it carries on from here.",
            style = MaterialTheme.typography.labelSmall,
          )
          OutlinedButton(onClick = onStop) { Text("Stop") }
        }
        state is DownloadState.Checking -> {
          LinearProgressIndicator(Modifier.fillMaxWidth())
          Text("Checking and unpacking…", style = MaterialTheme.typography.labelSmall)
        }
        isDone -> Text("On this phone", style = MaterialTheme.typography.labelLarge)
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
