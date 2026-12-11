package io.github.rdilipkumar.companion.ui

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.models.SpeechCatalog
import io.github.rdilipkumar.companion.models.SpeechPart
import io.github.rdilipkumar.companion.voice.SpeechSlot
import io.github.rdilipkumar.companion.voice.options.CustomSpeechModels
import io.github.rdilipkumar.companion.voice.options.ListenOptions
import io.github.rdilipkumar.companion.voice.options.VoiceOptions

/** One row in a speech section: a model that can do that job. */
private class SlotChoice(
  val id: String?,
  val name: String,
  val description: String,
  /** The download it needs, if it's a built-in one. */
  val part: SpeechPart?,
  /** Set for the user's own models, which can be removed. */
  val own: io.github.rdilipkumar.companion.voice.options.CustomSpeechModel?,
)

/** Models > the four speech jobs, each with the one in use, built-ins, the user's own, and a way to add one. */
@Composable
internal fun SpeechSlotsSection(viewModel: CompanionViewModel) {
  val downloads by viewModel.downloads.collectAsStateWithLifecycle()
  val installed by viewModel.speechInstalled.collectAsStateWithLifecycle()
  val customSpeech by viewModel.customSpeech.collectAsStateWithLifecycle()
  val message by viewModel.customSpeechMessage.collectAsStateWithLifecycle()
  val voiceId by viewModel.settings.voiceId.collectAsStateWithLifecycle()
  val listenId by viewModel.settings.listenId.collectAsStateWithLifecycle()
  val wakeId by viewModel.settings.wakeModelId.collectAsStateWithLifecycle()
  val detectorId by viewModel.settings.detectorModelId.collectAsStateWithLifecycle()
  val wakePhrase by viewModel.settings.wakePhrase.collectAsStateWithLifecycle()
  var addingTo by rememberSaveable { mutableStateOf<SpeechSlot?>(null) }
  val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
    val slot = addingTo
    if (uri != null && slot != null) viewModel.addCustomSpeech(uri, slot)
  }

  fun own(slot: SpeechSlot) = customSpeech.filter { it.kind.slot == slot }
    .map { SlotChoice(it.id, it.name, "Your own ${it.kind.label}.", null, it) }

  SpeechSlot.entries.forEach { slot ->
    val choices: List<SlotChoice> = when (slot) {
      SpeechSlot.WAKE_WORD -> listOf(SlotChoice(null, "Built-in wake word", SpeechCatalog.WAKE_WORD.description, SpeechCatalog.WAKE_WORD, null)) + own(slot)
      SpeechSlot.DETECTOR -> listOf(SlotChoice(null, "Built-in speech detector", SpeechCatalog.VOICE_DETECTOR.description, SpeechCatalog.VOICE_DETECTOR, null)) + own(slot)
      SpeechSlot.LISTEN -> ListenOptions.all.map { option ->
        SlotChoice(option.id, option.name, option.description, SpeechCatalog.byIdOrNull(option.partId), customSpeech.firstOrNull { it.id == option.id })
      }
      SpeechSlot.VOICE -> VoiceOptions.all.map { option ->
        SlotChoice(option.id, option.name, option.description, SpeechCatalog.byIdOrNull(option.partId), customSpeech.firstOrNull { it.id == option.id })
      }
    }
    val chosen: String? = when (slot) {
      SpeechSlot.WAKE_WORD -> wakeId
      SpeechSlot.DETECTOR -> detectorId
      SpeechSlot.LISTEN -> listenId
      SpeechSlot.VOICE -> voiceId
    }
    SectionTitle(slot.title, slot.about)
    SurfaceCard {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEachIndexed { index, choice ->
          if (index > 0) HorizontalDivider(color = harness.line)
          ChoiceRow(
            choice = choice,
            inUse = choice.id == chosen,
            downloaded = choice.part == null || choice.part.id in installed,
            download = choice.part?.let { downloads[it.id] },
            onUse = {
              when (slot) {
                SpeechSlot.WAKE_WORD -> viewModel.chooseWakeModel(choice.id)
                SpeechSlot.DETECTOR -> viewModel.chooseDetector(choice.id)
                SpeechSlot.LISTEN -> choice.id?.let(viewModel::chooseListen)
                SpeechSlot.VOICE -> choice.id?.let(viewModel::chooseVoice)
              }
            },
            onDownload = { choice.part?.let(viewModel::startSpeechDownload) },
            onRemove = choice.own?.let { own -> { viewModel.removeCustomSpeech(own) } },
          )
        }
        if (slot == SpeechSlot.WAKE_WORD) {
          WakePhraseEditor(wakePhrase, viewModel::setWakePhrase)
          val tuning by viewModel.wakeTuning.collectAsStateWithLifecycle()
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = viewModel::tuneWake) { Text("Record my voice") }
            if (viewModel.canSaveWakeTuning) TextButton(onClick = viewModel::saveWakeTuning) { Text("Save") }
          }
          Text(
            tuning ?: "Say your phrase 3 times; it checks it can hear you and adjusts to how you say it.",
            fontSize = 12.sp,
            lineHeight = 16.sp,
            color = harness.ink2,
          )
        }
        OutlinedButton(onClick = {
          addingTo = slot
          pickFolder.launch(null)
        }) { Text("Add your own ${slot.title.lowercase()} model") }
        if (addingTo == slot) message?.let { Text(it, fontSize = 12.sp, lineHeight = 16.sp, color = harness.ink2) }
      }
    }
  }
  Text("Your own models: ${CustomSpeechModels.SUPPORTED}", fontSize = 12.sp, lineHeight = 16.sp, color = harness.ink2)
}

@Composable
private fun ChoiceRow(
  choice: SlotChoice,
  inUse: Boolean,
  downloaded: Boolean,
  download: DownloadState?,
  onUse: () -> Unit,
  onDownload: () -> Unit,
  onRemove: (() -> Unit)?,
) {
  val context = LocalContext.current
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Column(Modifier.weight(1f)) {
      Text(choice.name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = harness.ink)
      Text(choice.description, fontSize = 12.sp, lineHeight = 16.sp, color = harness.ink2)
      when (download) {
        is DownloadState.Running -> Text(
          "Downloading ${Formatter.formatFileSize(context, download.doneBytes)} of ${Formatter.formatFileSize(context, download.totalBytes)}",
          fontSize = 12.sp,
          color = harness.ink2,
        )
        is DownloadState.Failed -> Text(download.message, fontSize = 12.sp, color = harness.heavy)
        else -> Unit
      }
    }
    when {
      inUse && downloaded -> Pill("In use", harness.goodSoft, harness.good, dot = true)
      !downloaded && choice.part != null && download !is DownloadState.Running ->
        OutlinedButton(onClick = onDownload) { Text("Get ${Formatter.formatFileSize(context, choice.part.sizeBytes)}") }
      downloaded -> OutlinedButton(onClick = onUse) { Text("Use") }
    }
    onRemove?.let { TextButton(onClick = it) { Text("Remove") } }
  }
}

@Composable
private fun WakePhraseEditor(current: String, onSave: (String) -> String?) {
  var text by remember(current) { mutableStateOf(current) }
  var problem by remember { mutableStateOf<String?>(null) }
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedTextField(text, { text = it }, label = { Text("Wake phrase") }, singleLine = true, modifier = Modifier.weight(1f))
    TextButton(onClick = { problem = onSave(text) ?: "Saved. Say \"${text.trim()}\" to wake it." }, enabled = text.trim() != current) { Text("Save") }
  }
  problem?.let { Text(it, fontSize = 12.sp, color = harness.ink2) }
}
