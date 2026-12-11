package io.github.rdilipkumar.companion.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    ScreenHeader("Rodeai") { BrainPill(brain, reading) }
    BrainStatus(brain, reading)
    VoiceBar(voiceStatus)
    LazyColumn(
      state = listState,
      modifier = Modifier.weight(1f).fillMaxWidth(),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (lines.isEmpty() && brain is BrainState.Ready) {
        item { Welcome(onPick = viewModel::send) }
      }
      items(lines, key = { it.id }) { line -> ChatBubble(line) }
    }
    approval?.let { request ->
      Column(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(harness.surface)
          .border(1.dp, harness.line, RoundedCornerShape(24.dp)).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text("Allow this?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = harness.ink)
        Text(request.question, fontSize = 14.sp, lineHeight = 20.sp, color = harness.ink2)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { viewModel.answerApproval(request.id, false) },
            modifier = Modifier.weight(1f).height(48.dp),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, harness.line),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = harness.ink),
          ) { Text("Don't", fontSize = 15.sp) }
          Button(
            onClick = {
              viewModel.answerApproval(request.id, true)
              // Only for a tap or typing in the app behind: anything else, like opening another app, needs this one in front.
              if (request.stepAside) (context as? Activity)?.moveTaskToBack(true)
            },
            modifier = Modifier.weight(1.4f).height(48.dp),
            shape = RoundedCornerShape(24.dp),
          ) { Text("Allow", fontSize = 15.sp) }
        }
      }
    }
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        modifier = Modifier.weight(1f),
        placeholder = { Text("Message", color = harness.ink2) },
        maxLines = 4,
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
          focusedContainerColor = harness.surface,
          unfocusedContainerColor = harness.surface,
          unfocusedBorderColor = harness.line,
          focusedBorderColor = harness.accent,
        ),
      )
      val canSend = brain is BrainState.Ready && draft.isNotBlank()
      FilledIconButton(
        onClick = {
          if (writing) {
            viewModel.stop()
          } else {
            viewModel.send(draft)
            draft = ""
          }
        },
        enabled = writing || canSend,
        modifier = Modifier.size(52.dp),
        colors = IconButtonDefaults.filledIconButtonColors(
          containerColor = harness.accent,
          contentColor = harness.onAccent,
          disabledContainerColor = harness.free,
          disabledContentColor = harness.ink2,
        ),
      ) {
        Icon(if (writing) HarnessIcons.Stop else HarnessIcons.Send, contentDescription = if (writing) "Stop" else "Send")
      }
    }
  }
}

@Composable
private fun BrainPill(brain: BrainState, reading: Float?) {
  val c = harness
  when {
    reading != null -> Pill("Reading ${(reading * 100).toInt()}%", c.accentSoft, c.accent)
    brain is BrainState.Ready -> Pill("Ready", c.goodSoft, c.good, dot = true)
    brain is BrainState.Loading -> Pill("Loading", c.accentSoft, c.accent)
    brain is BrainState.NoModel -> Pill("No model", c.heavySoft, c.heavy)
    else -> Pill("Not loaded", c.heavySoft, c.heavy)
  }
}

private val suggestions = listOf("What's the time?", "Is Wi-Fi on?", "Turn on Do Not Disturb", "What can you do?")

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Welcome(onPick: (String) -> Unit) {
  SurfaceCard {
    Eyebrow("Ready on this phone")
    Text(
      "Ask it anything, or ask it to do something on this phone. Type below, or tap Listen and say your wake phrase (\"Hey Companion\" unless you change it in Models). " +
        "Everything runs here, and nothing you say is sent anywhere.",
      fontSize = 14.sp,
      lineHeight = 20.sp,
      color = harness.ink2,
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      suggestions.forEach { text ->
        Box(
          Modifier.height(44.dp).clickable(role = Role.Button) { onPick(text) },
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text,
            modifier = Modifier.clip(RoundedCornerShape(17.dp)).border(1.dp, harness.line, RoundedCornerShape(17.dp))
              .padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = harness.ink,
          )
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
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Button(
      onClick = {
        if (isOn) {
          CompanionService.stop(context)
        } else if (context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
          CompanionService.start(context)
        } else {
          askPermissions.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS))
        }
      },
      modifier = Modifier.height(44.dp),
      shape = RoundedCornerShape(22.dp),
      colors = ButtonDefaults.buttonColors(containerColor = harness.accentSoft, contentColor = harness.accent),
      contentPadding = PaddingValues(horizontal = 16.dp),
    ) {
      Icon(if (isOn) HarnessIcons.MicOff else HarnessIcons.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
      Text(if (isOn) "Stop" else "Listen", Modifier.padding(start = 8.dp), fontSize = 14.sp)
    }
    val text = when {
      micRefused -> "Listening needs the microphone permission."
      status == VoiceStatus.Off -> "Talk hands-free, even with the screen off"
      else -> CompanionService.describe(status)
    }
    Text(
      text = text,
      fontSize = 13.sp,
      lineHeight = 18.sp,
      color = if (status is VoiceStatus.Failed || micRefused) harness.heavy else harness.ink2,
    )
  }
}

@Composable
private fun BrainStatus(brain: BrainState, reading: Float?) {
  val c = harness
  val card = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
  when {
    reading != null -> SurfaceCard(card) {
      Eyebrow("Reading its instructions and tools")
      Text("${(reading * 100).toInt()}%", fontSize = 34.sp, lineHeight = 38.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
      ProgressLine(reading)
      Text(
        "This happens only after they change (a tool switched, an update). Otherwise it's ready about 10 seconds after opening.",
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = c.ink2,
      )
    }
    brain is BrainState.Ready -> Unit
    brain is BrainState.NoModel -> SurfaceCard(card) {
      Eyebrow("No model yet")
      Text("Open the Models tab to download one or add your own.", fontSize = 14.sp, color = c.ink2)
    }
    brain is BrainState.Failed -> SurfaceCard(card) {
      Eyebrow("The model didn't load")
      Text(brain.message, fontSize = 14.sp, lineHeight = 20.sp, color = c.heavy)
    }
    brain is BrainState.Loading -> SurfaceCard(card) {
      Eyebrow("Loading the model")
      Text(brain.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = c.ink)
      ProgressLine(null)
      Text("About 10 seconds.", fontSize = 13.sp, color = c.ink2)
    }
  }
}

@Composable
private fun ChatBubble(line: io.github.rdilipkumar.companion.agent.ChatLine) {
  val c = harness
  Column(
    modifier = Modifier.fillMaxWidth(),
    horizontalAlignment = if (line.fromUser) Alignment.End else Alignment.Start,
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    val shown = if (line.fromUser) line.text else MoodTags.strip(line.text).trimStart()
    line.toolUses.forEach { use -> ToolStep(use.call.name, use.result) }
    if (shown.isNotEmpty()) {
      Text(
        text = shown,
        modifier = Modifier
          .widthIn(max = 320.dp)
          .clip(if (line.fromUser) userShape else replyShape)
          .background(if (line.fromUser) c.accent else c.surface)
          .padding(horizontal = 14.dp, vertical = 10.dp),
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = if (line.fromUser) c.onAccent else c.ink,
      )
    }
    line.note?.let {
      Text(text = it, modifier = Modifier.padding(horizontal = 6.dp), fontSize = 11.sp, color = c.ink2)
    }
  }
}

private val userShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 6.dp, bottomStart = 20.dp)
private val replyShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomEnd = 20.dp, bottomStart = 6.dp)

/** One tool the model used, with the first line of what it answered. */
@Composable
private fun ToolStep(name: String, result: String) {
  val c = harness
  val failed = result.startsWith("Error")
  Row(
    Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(14.dp)).background(if (failed) c.heavySoft else c.free)
      .padding(horizontal = 10.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.Top,
  ) {
    Icon(HarnessIcons.Tool, contentDescription = null, tint = if (failed) c.heavy else c.ink2, modifier = Modifier.size(16.dp).padding(top = 1.dp))
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(name, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (failed) c.heavy else c.ink2)
      Text(
        result.lineSequence().first().removeSuffix(":"),
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = c.ink,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}
