package io.github.rdilipkumar.companion.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.agent.BrainState
import io.github.rdilipkumar.companion.agent.MoodTags
import io.github.rdilipkumar.companion.service.CompanionService
import io.github.rdilipkumar.companion.voice.VoiceStatus

@Composable
fun ChatScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier) {
  val lines by viewModel.lines.collectAsStateWithLifecycle()
  val brain by viewModel.brain.collectAsStateWithLifecycle()
  val reading by viewModel.readingInstructions.collectAsStateWithLifecycle()
  val writing by viewModel.writing.collectAsStateWithLifecycle()
  val voiceStatus by viewModel.voice.status.collectAsStateWithLifecycle()
  val approval by viewModel.approvals.pending.collectAsStateWithLifecycle()
  val context = LocalContext.current
  var draft by rememberSaveable { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(lines.size, lines.lastOrNull()?.text?.length) {
    if (lines.isNotEmpty()) listState.scrollToItem(lines.lastIndex, Int.MAX_VALUE)
  }

  Column(modifier) {
    BrainStatus(brain, reading)
    VoiceBar(voiceStatus)
    if (lines.isEmpty() && brain is BrainState.Ready) {
      Text(
        "Type a message below, or tap Listen and say \"Hey Companion\". Everything runs on this phone, and nothing you say is sent anywhere.",
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      items(lines, key = { it.id }) { line -> ChatBubble(line) }
    }
    approval?.let { request ->
      Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
      ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(request.question, style = MaterialTheme.typography.bodyMedium)
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { viewModel.answerApproval(request.id, false) }) { Text("Don't") }
            Button(
              onClick = {
                viewModel.answerApproval(request.id, true)
                (context as? Activity)?.moveTaskToBack(true)
              },
            ) { Text("Allow") }
          }
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier.weight(1f),
        placeholder = { Text("Message") },
        maxLines = 4,
      )
      if (writing) {
        FilledIconButton(onClick = viewModel::stop) {
          Icon(Icons.Filled.Stop, contentDescription = "Stop")
        }
      } else {
        FilledIconButton(
          onClick = {
            viewModel.send(draft)
            draft = ""
          },
          enabled = brain is BrainState.Ready && draft.isNotBlank(),
        ) {
          Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
        }
      }
    }
  }
}

@Composable
private fun VoiceBar(status: VoiceStatus) {
  val context = LocalContext.current
  var micRefused by rememberSaveable { mutableStateOf(false) }
  val askPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { results ->
    micRefused = results[Manifest.permission.RECORD_AUDIO] != true
    if (!micRefused) CompanionService.start(context)
  }
  val isOn = status != VoiceStatus.Off && status !is VoiceStatus.Failed
  Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    FilledTonalButton(
      onClick = {
        if (isOn) {
          CompanionService.stop(context)
        } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
          CompanionService.start(context)
        } else {
          askPermissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
        }
      },
    ) {
      Icon(if (isOn) Icons.Filled.MicOff else Icons.Filled.Mic, contentDescription = null)
      Text(if (isOn) "Stop" else "Listen", Modifier.padding(start = 8.dp))
    }
    val text = when {
      micRefused -> "Listening needs the microphone permission."
      status == VoiceStatus.Off -> "Talk hands-free, even with the screen off"
      else -> CompanionService.describe(status)
    }
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = if (status is VoiceStatus.Failed || micRefused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
private fun BrainStatus(brain: BrainState, reading: Float?) {
  when {
    reading != null -> Column {
      StatusText(
        "Reading its instructions and tools: ${(reading * 100).toInt()}%. This happens only after they change " +
          "(a tool switched, a fact saved, an update); otherwise it's ready about 10 seconds after opening.",
      )
      LinearProgressIndicator(progress = { reading }, modifier = Modifier.fillMaxWidth())
    }
    brain is BrainState.Ready -> Unit
    brain is BrainState.NoModel -> StatusText("It has no brain yet. Open the Models tab to get one.")
    brain is BrainState.Failed -> StatusText(brain.message, isError = true)
    brain is BrainState.Loading -> Column {
      StatusText("Loading the brain (${brain.name}). This takes about 10 seconds.")
      LinearProgressIndicator(Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun StatusText(text: String, isError: Boolean = false) {
  Text(
    text = text,
    modifier = Modifier.fillMaxWidth().padding(16.dp),
    style = MaterialTheme.typography.bodyMedium,
    color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun ChatBubble(line: io.github.rdilipkumar.companion.agent.ChatLine) {
  val colors = MaterialTheme.colorScheme
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (line.fromUser) Alignment.End else Alignment.Start,
  ) {
    val shown = if (line.fromUser) line.text else MoodTags.strip(line.text).trimStart()
    if (shown.isNotEmpty()) {
      Text(
        text = shown,
        modifier = Modifier
          .widthIn(max = 320.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(if (line.fromUser) colors.primaryContainer else colors.surfaceVariant)
          .padding(horizontal = 14.dp, vertical = 10.dp),
        color = if (line.fromUser) colors.onPrimaryContainer else colors.onSurfaceVariant,
      )
    }
    line.toolUses.forEach { use ->
      Text(
        text = use.result.lineSequence().first().removeSuffix(":"),
        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (use.result.startsWith("Error")) colors.error else colors.primary,
      )
    }
    line.note?.let {
      Text(
        text = it,
        modifier = Modifier.padding(top = 4.dp, start = 4.dp, end = 4.dp),
        style = MaterialTheme.typography.labelSmall,
        color = colors.onSurfaceVariant,
      )
    }
  }
}
