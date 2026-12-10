package io.github.rdilipkumar.companion.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.rdilipkumar.companion.CompanionApp
import io.github.rdilipkumar.companion.agent.AgentPrompts
import io.github.rdilipkumar.companion.agent.BrainState
import io.github.rdilipkumar.companion.connectors.phone.ShizukuShell
import io.github.rdilipkumar.companion.connectors.phone.ShizukuState
import io.github.rdilipkumar.companion.connectors.screen.ScreenService
import io.github.rdilipkumar.companion.models.CatalogModel
import io.github.rdilipkumar.companion.models.DownloadProgress
import io.github.rdilipkumar.companion.models.ModelDownloader
import io.github.rdilipkumar.companion.models.SpeechCatalog
import io.github.rdilipkumar.companion.models.SpeechInstaller
import io.github.rdilipkumar.companion.models.SpeechPart
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "Companion"

sealed interface DownloadState {
  data object Idle : DownloadState
  data class Running(val doneBytes: Long, val totalBytes: Long) : DownloadState
  data object Checking : DownloadState
  data class Failed(val message: String) : DownloadState
}

/** What the screens need. The chat and the model live in [io.github.rdilipkumar.companion.agent.Conversation]. */
class CompanionViewModel(app: Application) : AndroidViewModel(app) {
  private val conversation = (app as CompanionApp).conversation
  private val store = conversation.store
  val voice = (app as CompanionApp).voice
  val settings = (app as CompanionApp).settings
  val connectors = (app as CompanionApp).connectors
  val approvals = (app as CompanionApp).approvals
  val screenControl = ScreenService.current

  val lines = conversation.lines
  val brain = conversation.brain
  val writing = conversation.writing
  val localModels = conversation.localModels
  val selectedPath = conversation.selectedPath

  private val _shizuku = MutableStateFlow(ShizukuShell.state(app))
  val shizuku: StateFlow<ShizukuState> = _shizuku.asStateFlow()

  private val _shizukuRefused = MutableStateFlow(false)
  val shizukuRefused: StateFlow<Boolean> = _shizukuRefused.asStateFlow()

  private val _hasFileAccess = MutableStateFlow(false)
  val hasFileAccess: StateFlow<Boolean> = _hasFileAccess.asStateFlow()

  private val _downloads = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
  val downloads: StateFlow<Map<String, DownloadState>> = _downloads.asStateFlow()

  private val _speechInstalled = MutableStateFlow<Set<String>>(emptySet())
  val speechInstalled: StateFlow<Set<String>> = _speechInstalled.asStateFlow()

  val pasteDirPath: String = store.pasteDir.path

  private val downloadJobs = mutableMapOf<String, Job>()

  /** For screenshots over adb, which never tap the screen. */
  val requestedTab = MutableStateFlow<Int?>(null)

  init {
    refreshModels()
  }

  fun refreshModels() {
    _hasFileAccess.value = store.hasAllFilesAccess()
    conversation.refreshModels()
    _speechInstalled.value = SpeechCatalog.all.filter { it.isInstalled(voice.speechRoot) }.map { it.id }.toSet()
  }

  fun chooseModel(path: String) = conversation.chooseModel(path)

  fun send(text: String) = conversation.send(text)

  fun stop() = conversation.stopReply()

  fun chooseVoice(id: String) {
    settings.setVoice(id)
    conversation.refreshSystemPrompt()
    voice.restartIfOn()
  }

  fun chooseListen(id: String) {
    settings.setListen(id)
    voice.restartIfOn()
  }

  fun setPacing(on: Boolean) {
    settings.setPacing(on)
    voice.restartIfOn()
  }

  fun chooseVault(uri: Uri) {
    val resolver = getApplication<Application>().contentResolver
    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    resolver.takePersistableUriPermission(uri, flags)
    settings.vaultUri.value?.let(Uri::parse)?.takeIf { it != uri }?.let { old ->
      if (resolver.persistedUriPermissions.any { it.uri == old }) resolver.releasePersistableUriPermission(old, flags)
    }
    settings.setVaultUri(uri.toString())
    conversation.refreshSystemPrompt()
  }

  fun vaultLabel(uri: String): String =
    DocumentsContract.getTreeDocumentId(Uri.parse(uri)).substringAfter(':').ifEmpty { "Phone storage" }

  fun answerApproval(id: Long, allowed: Boolean) = approvals.answer(id, allowed)

  fun instructions(): String = conversation.instructionsForDisplay()

  fun saveInstructions(text: String) {
    val trimmed = text.trim()
    settings.setCustomInstructions(trimmed.takeIf { it.isNotEmpty() && it != AgentPrompts.TOOL_INSTRUCTIONS })
    conversation.refreshSystemPrompt()
  }

  fun resetInstructions() = saveInstructions(AgentPrompts.TOOL_INSTRUCTIONS)

  fun refreshShizuku() {
    _shizuku.value = ShizukuShell.state(getApplication())
  }

  fun allowShizuku() {
    _shizukuRefused.value = false
    ShizukuShell.requestAllow { granted ->
      refreshShizuku()
      _shizukuRefused.value = !granted
    }
  }

  fun setPanelOn(on: Boolean) = settings.setPanelOn(on)

  fun setConnectorOn(id: String, on: Boolean) {
    settings.setConnectorOn(id, on)
    conversation.refreshSystemPrompt()
  }

  fun setRealSounds(on: Boolean) {
    settings.setRealSounds(on)
    conversation.refreshSystemPrompt()
    voice.restartIfOn()
  }

  /** For tests over adb, which never tap the screen: waits for the model, then sends. */
  fun sendWhenReady(text: String) {
    viewModelScope.launch {
      brain.first { it is BrainState.Ready }
      writing.first { !it }
      send(text)
    }
  }

  fun startDownload(model: CatalogModel) = startJob(model.id, model.sizeBytes) { onProgress ->
    ModelDownloader.download(model.url, model.sizeBytes, model.sha256, File(store.downloadDir, model.fileName), onProgress = onProgress)
  }

  fun stopDownload(model: CatalogModel) {
    downloadJobs[model.id]?.cancel()
  }

  fun startSpeechDownload(part: SpeechPart) = startJob(part.id, part.sizeBytes) { onProgress ->
    SpeechInstaller.install(part, voice.speechRoot, onProgress)
  }

  fun stopSpeechDownload(part: SpeechPart) {
    downloadJobs[part.id]?.cancel()
  }

  private fun startJob(id: String, sizeBytes: Long, work: suspend ((DownloadProgress) -> Unit) -> Unit) {
    if (downloadJobs[id]?.isActive == true) return
    downloadJobs[id] = viewModelScope.launch {
      setDownload(id, DownloadState.Running(0, sizeBytes))
      try {
        work { progress ->
          setDownload(
            id,
            when (progress) {
              is DownloadProgress.Bytes -> DownloadState.Running(progress.doneBytes, progress.totalBytes)
              DownloadProgress.Checking -> DownloadState.Checking
            },
          )
        }
        setDownload(id, DownloadState.Idle)
        refreshModels()
      } catch (e: CancellationException) {
        setDownload(id, DownloadState.Idle)
        throw e
      } catch (e: IOException) {
        Log.e(TAG, "Download of $id failed", e)
        setDownload(id, DownloadState.Failed(e.message ?: "Download failed"))
      }
    }
  }

  fun isDownloaded(model: CatalogModel): Boolean = localModels.value.any { it.name == model.fileName && it.sizeBytes == model.sizeBytes }

  private fun setDownload(id: String, state: DownloadState) {
    _downloads.update { it + (id to state) }
  }
}
