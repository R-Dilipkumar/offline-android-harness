package io.github.rdilipkumar.companion.ui

import kotlinx.coroutines.delay
import io.github.rdilipkumar.companion.voice.WakeCalibration
import io.github.rdilipkumar.companion.voice.WakeTokens
import io.github.rdilipkumar.companion.voice.SpeechSlot
import io.github.rdilipkumar.companion.connectors.custom.PackStore
import io.github.rdilipkumar.companion.connectors.custom.ConnectorPack
import io.github.rdilipkumar.companion.agent.LogKind
import io.github.rdilipkumar.companion.connectors.vault.MemoryNote
import io.github.rdilipkumar.companion.connectors.vault.VaultConnector
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.LogEntry
import io.github.rdilipkumar.companion.agent.ActionLog
import io.github.rdilipkumar.companion.agent.LogPlace
import io.github.rdilipkumar.companion.connectors.custom.CustomParam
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
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.connectors.custom.CustomAction
import io.github.rdilipkumar.companion.connectors.custom.CustomTool
import io.github.rdilipkumar.companion.connectors.custom.CustomTools
import io.github.rdilipkumar.companion.connectors.custom.CustomToolsConnector
import io.github.rdilipkumar.companion.connectors.custom.ToolDraftException
import io.github.rdilipkumar.companion.connectors.shell.ShellRisk
import io.github.rdilipkumar.companion.service.ModelReadyService
import io.github.rdilipkumar.companion.settings.ToolConfig
import io.github.rdilipkumar.companion.connectors.phone.ShizukuShell
import io.github.rdilipkumar.companion.connectors.phone.PhoneSettingEntry
import io.github.rdilipkumar.companion.connectors.phone.ShizukuState
import io.github.rdilipkumar.companion.connectors.screen.ScreenService
import io.github.rdilipkumar.companion.models.CatalogModel
import io.github.rdilipkumar.companion.models.DownloadProgress
import io.github.rdilipkumar.companion.models.ModelDownloader
import io.github.rdilipkumar.companion.models.SpeechCatalog
import io.github.rdilipkumar.companion.models.SpeechInstaller
import io.github.rdilipkumar.companion.models.SpeechPart
import io.github.rdilipkumar.companion.models.FolderImporter
import io.github.rdilipkumar.companion.voice.options.CustomSpeechModel
import io.github.rdilipkumar.companion.voice.options.CustomSpeechModels
import io.github.rdilipkumar.companion.voice.options.ListenOptions
import io.github.rdilipkumar.companion.voice.options.VoiceOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
private const val DRAFT_REPLY_TOKENS = 300

sealed interface DraftState {
  data object Idle : DraftState
  data object Working : DraftState
  data class Done(val tool: CustomTool) : DraftState
  data class Failed(val message: String) : DraftState
}

sealed interface DownloadState {
  data object Idle : DownloadState
  data class Running(val doneBytes: Long, val totalBytes: Long) : DownloadState
  data object Checking : DownloadState
  data class Failed(val message: String) : DownloadState
}

/** What the screens need. The chat and the model live in [io.github.rdilipkumar.companion.agent.Conversation]. */
private const val MAX_ACTION_NAME_CHARS = 36

private const val PACKS_FOLDER = "connectors"

private const val WAKE_CLIPS = 3
private const val WAKE_CLIP_MS = 3500
private const val BEEP_MS = 150
private const val BEEP_VOLUME = 80
private const val WAKE_PAUSE_MS = 1200L

class CompanionViewModel(app: Application) : AndroidViewModel(app) {
  private val companionApp = app as CompanionApp
  private val conversation = (app as CompanionApp).conversation
  private val store = conversation.store
  val voice = (app as CompanionApp).voice
  val settings = (app as CompanionApp).settings
  val connectors = (app as CompanionApp).connectors
  val approvals = (app as CompanionApp).approvals
  val screenControl = ScreenService.current
  private val customToolStore = (app as CompanionApp).customTools
  private val shellRunner = (app as CompanionApp).shellRunner
  private val contacts = (app as CompanionApp).contacts
  val customTools = customToolStore.tools
  val customToolsError = customToolStore.loadError
  val toolConfigs = settings.toolConfigs
  val memoryFolderPath: String = (app as CompanionApp).memoryFolder.path

  val lines = conversation.lines
  val brain = conversation.brain
  val writing = conversation.writing
  val readingInstructions = conversation.readingInstructions
  val localModels = conversation.localModels
  val selectedPath = conversation.selectedPath

  private val _shizuku = MutableStateFlow(ShizukuShell.state(app))
  val shizuku: StateFlow<ShizukuState> = _shizuku.asStateFlow()

  private val _shizukuRefused = MutableStateFlow(false)
  val shizukuRefused: StateFlow<Boolean> = _shizukuRefused.asStateFlow()

  private val _hasFileAccess = MutableStateFlow(false)
  val hasFileAccess: StateFlow<Boolean> = _hasFileAccess.asStateFlow()

  private val _hasContacts = MutableStateFlow(false)
  val hasContacts: StateFlow<Boolean> = _hasContacts.asStateFlow()

  private val _draft = MutableStateFlow<DraftState>(DraftState.Idle)
  val draft: StateFlow<DraftState> = _draft.asStateFlow()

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

  fun resetSettings() {
    settings.resetToDefaults()
    conversation.refreshSystemPrompt()
    voice.restartIfOn()
  }

  fun refreshShizuku() {
    _shizuku.value = ShizukuShell.state(getApplication())
  }

  fun setKeepModelReady(on: Boolean) {
    settings.setKeepModelReady(on)
    if (on) ModelReadyService.start(getApplication()) else ModelReadyService.stop(getApplication())
  }

  private val termux = (app as CompanionApp).termux
  private val _termuxReady = MutableStateFlow(false)
  /** Termux is installed and lets this app run commands in it. */
  val termuxReady: StateFlow<Boolean> = _termuxReady.asStateFlow()

  fun termuxInstalled(): Boolean = termux.isInstalled()

  fun refreshPermissions() {
    _termuxReady.value = termux.isInstalled() && termux.isAllowed()
    _hasFileAccess.value = store.hasAllFilesAccess()
    _hasContacts.value = contacts.hasAccess()
    refreshShizuku()
  }

  fun setToolOn(name: String, on: Boolean) = changeTool(name) { it.copy(on = on) }

  fun setToolAskFirst(name: String, ask: Boolean) = changeTool(name) { it.copy(askFirst = ask) }

  fun setToolDescription(name: String, description: String?) = changeTool(name) { it.copy(description = description) }

  private fun changeTool(name: String, change: (ToolConfig) -> ToolConfig) {
    settings.setToolConfig(name, change(settings.toolConfig(name)))
    conversation.refreshSystemPrompt()
  }

  /** Every way [tool] can't be saved yet, in plain words. [editing] is its name before this edit, if it was saved before. */
  fun customToolProblems(tool: CustomTool, editing: String?): List<String> {
    val problems = CustomTools.problems(tool, connectors.allToolNames() - setOfNotNull(editing))
    if (problems.isNotEmpty() || tool.action != CustomAction.SHELL) return problems
    val verdict = shellRunner.verdict(CustomTools.shellCommand(tool, tool.params.associate { it.name to "x" }))
    return if (verdict.risk == ShellRisk.BLOCKED) listOf("This command never runs from the app: ${verdict.reason}.") else emptyList()
  }

  /** Saves [tool]; returns why it couldn't be saved, or null. */
  fun saveCustomTool(tool: CustomTool, editing: String?): String? {
    customToolProblems(tool, editing).firstOrNull()?.let { return it }
    try {
      customToolStore.save(tool, editing)
    } catch (e: IOException) {
      Log.e(TAG, "Couldn't save the tool ${tool.name}", e)
      return e.message ?: "The tool couldn't be saved."
    }
    if (editing == null) {
      val changes = when (tool.action) {
        CustomAction.SHELL -> shellRunner.verdict(CustomTools.shellCommand(tool, tool.params.associate { it.name to "x" })).risk != ShellRisk.READ
        CustomAction.LINK -> false
        CustomAction.INTENT, CustomAction.TERMUX -> true
      }
      // Made by hand, so it's checked: on, and asking only when it can change something.
      settings.setToolConfig(tool.name, settings.toolConfig(tool.name).copy(on = true, askFirst = changes))
    }
    if (editing != null && editing != tool.name) {
      settings.setToolConfig(tool.name, settings.toolConfig(editing))
      settings.setToolConfig(editing, ToolConfig())
    }
    conversation.refreshSystemPrompt()
    return null
  }

  /** The example connector files that come with the app. */
  fun examplePacks(): List<ConnectorPack> {
    val assets = getApplication<Application>().assets
    return assets.list(PACKS_FOLDER).orEmpty().sorted().mapNotNull { file ->
      try {
        CustomTools.decodePack(assets.open("$PACKS_FOLDER/$file").bufferedReader().use { it.readText() })
      } catch (e: ToolDraftException) {
        Log.e(TAG, "The example connector $file couldn't be read", e)
        null
      }
    }
  }

  val installedPacks = companionApp.packStore.packs

  fun appInstalled(packageName: String): Boolean = try {
    getApplication<Application>().packageManager.getPackageInfo(packageName, 0)
    true
  } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
    false
  }

  /**
   * Installs a connector file as one unit (replacing an installed one with the same name). Its actions start switched
   * off, and all but links ask before each run, until the user checks them. Returns what happened.
   */
  fun importPack(pack: ConnectorPack): String {
    val slug = PackStore.slugOf(pack.name)
    val replacing = installedPacks.value.firstOrNull { it.slug == slug }
    val taken = connectors.allToolNames() - replacing?.pack?.actions?.map { it.name }.orEmpty().toSet()
    val names = pack.actions.map { it.name }
    val problems = buildList {
      if (pack.actions.isEmpty()) add("It has no actions.")
      names.groupBy { it }.filter { it.value.size > 1 }.keys.forEach { add("Two actions are called $it.") }
      pack.actions.forEach { action -> CustomTools.problems(action, taken).forEach { add("${action.name}: $it") } }
    }
    if (problems.isNotEmpty()) return "${pack.name} wasn't added: ${problems.joinToString(" ")}"
    // Only an action that is exactly as before keeps its switches; a new or changed one goes back to off and asking
    // (links don't ask), before the file is saved, so a failed save leaves nothing switched on.
    val unchanged = replacing?.pack?.actions.orEmpty().toSet()
    replacing?.pack?.actions.orEmpty().filter { it !in pack.actions }.forEach { settings.setToolConfig(it.name, ToolConfig()) }
    pack.actions.filter { it !in unchanged }.forEach { settings.setToolConfig(it.name, ToolConfig()) }
    try {
      companionApp.packStore.install(pack)
    } catch (e: IOException) {
      return "${pack.name} couldn't be saved: ${e.message}"
    }
    conversation.refreshSystemPrompt()
    val changed = pack.actions.filter { it !in unchanged }.map { it.name }
    return if (replacing != null) {
      "Updated ${pack.name}." + if (changed.isEmpty()) "" else " New or changed, so switched off until you check them: ${changed.joinToString()}."
    } else
      "Added ${pack.name}: ${names.joinToString()}. They're switched off: check each in its card below, then switch it on."
  }

  fun removePack(slug: String): String {
    val installed = installedPacks.value.firstOrNull { it.slug == slug } ?: return "That connector isn't installed."
    try {
      companionApp.packStore.remove(slug)
    } catch (e: IOException) {
      return e.message ?: "It couldn't be removed."
    }
    installed.pack.actions.forEach { settings.setToolConfig(it.name, ToolConfig()) }
    conversation.refreshSystemPrompt()
    return "Removed ${installed.pack.name}."
  }

  fun exportPack(slug: String, uri: Uri): String {
    val installed = installedPacks.value.firstOrNull { it.slug == slug } ?: return "That connector isn't installed."
    return writePack(installed.pack, uri)
  }

  private fun writePack(pack: ConnectorPack, uri: Uri): String = try {
    val written = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()
      ?.use { it.write(CustomTools.encodePack(pack)) }
    if (written == null) "The file couldn't be written." else "Saved ${pack.name} (${pack.actions.size} actions)."
  } catch (e: IOException) {
    "The file couldn't be written: ${e.message}"
  }

  fun importPackFrom(uri: Uri): String = try {
    val text = getApplication<Application>().contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
    if (text == null) "The file couldn't be opened." else importPack(CustomTools.decodePack(text))
  } catch (e: ToolDraftException) {
    e.message ?: "The file couldn't be read."
  } catch (e: IOException) {
    "The file couldn't be read: ${e.message}"
  }

  /** Writes all the user's own actions as one connector file, to share or keep. */
  fun exportActions(uri: Uri): String = writePack(ConnectorPack("My actions", "Exported from Rodeai.", customToolStore.tools.value), uri)

  fun deleteCustomTool(name: String): String? {
    try {
      customToolStore.delete(name)
    } catch (e: IOException) {
      Log.e(TAG, "Couldn't delete the tool $name", e)
      return e.message ?: "The tool couldn't be deleted."
    }
    settings.setToolConfig(name, ToolConfig())
    conversation.refreshSystemPrompt()
    return null
  }

  fun draftTool(described: String) {
    if (_draft.value == DraftState.Working) return
    _draft.value = DraftState.Working
    viewModelScope.launch {
      _draft.value = try {
        val reply = conversation.answerOnce(CustomTools.DRAFT_INSTRUCTIONS, described.trim(), DRAFT_REPLY_TOKENS)
        DraftState.Done(CustomTools.parseDraft(reply))
      } catch (e: ToolDraftException) {
        DraftState.Failed(e.message ?: "The draft failed.")
      } catch (e: IllegalStateException) {
        DraftState.Failed(e.message ?: "The model couldn't write a draft.")
      }
    }
  }

  fun clearDraft() {
    if (_draft.value != DraftState.Working) _draft.value = DraftState.Idle
  }

  /** Runs [tool] now with [values], with the same checks as when the model uses it. Returns what it said. */
  suspend fun tryTool(tool: Tool, values: Map<String, String>): String =
    conversation.runToolNow(ToolCall(tool.spec.name, values.filterValues { it.isNotBlank() }), tool)

  fun toolFor(custom: CustomTool): Tool {
    val runner = connectors.all.filterIsInstance<CustomToolsConnector>().first()
    return Tool(CustomTools.spec(custom)) { runner.run(custom, it) }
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

  private val _customSpeech = MutableStateFlow(CustomSpeechModels.found)
  val customSpeech: StateFlow<List<CustomSpeechModel>> = _customSpeech.asStateFlow()

  /** What happened to the last voice model the user added, or null. */
  private val _customSpeechMessage = MutableStateFlow<String?>(null)
  val customSpeechMessage: StateFlow<String?> = _customSpeechMessage.asStateFlow()

  fun addCustomSpeech(tree: Uri, slot: SpeechSlot) {
    viewModelScope.launch {
      val resolver = getApplication<Application>().contentResolver
      val message = withContext(Dispatchers.IO) {
        val name = FolderImporter.folderName(resolver, tree).replace(Regex("[^\\w.\\- ]"), "_").trim().ifEmpty { "model" }
        val target = File(CustomSpeechModels.folder(voice.speechRoot), name)
        if (target.exists()) return@withContext "There's already a model called $name. Remove it first."
        _customSpeechMessage.value = "Copying $name…"
        try {
          FolderImporter.copy(resolver, tree, target) { bytes -> _customSpeechMessage.value = "Copying $name… ${bytes / 1_048_576} MB" }
        } catch (e: IOException) {
          target.deleteRecursively()
          return@withContext "Could not copy $name: ${e.message}"
        }
        CustomSpeechModels.markSlot(target, slot)
        val kind = CustomSpeechModels.detect(target)?.takeIf { it.slot == slot }
        if (kind == null) {
          target.deleteRecursively()
          return@withContext "$name isn't a model folder the app knows. ${CustomSpeechModels.SUPPORTED}"
        }
        CustomSpeechModels.refresh(voice.speechRoot)
        "Added $name as a ${kind.label}. Tap Use next to it to switch to it."
      }
      _customSpeech.value = CustomSpeechModels.found
      _customSpeechMessage.value = message
    }
  }

  fun chooseWakeModel(id: String?) {
    settings.setWakeModel(id)
    voice.restartIfOn()
  }

  fun chooseDetector(id: String?) {
    settings.setDetectorModel(id)
    voice.restartIfOn()
  }

  private val _brainFileMessage = MutableStateFlow<String?>(null)
  val brainFileMessage: StateFlow<String?> = _brainFileMessage.asStateFlow()

  /** Copies a .gguf the user picked into the app's models folder, checking it really is a GGUF file. */
  fun addBrainFile(uri: Uri) {
    viewModelScope.launch {
      val resolver = getApplication<Application>().contentResolver
      _brainFileMessage.value = withContext(Dispatchers.IO) {
        val name = resolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
          if (it.moveToFirst()) it.getString(0) else null
        } ?: "model.gguf"
        if (!name.lowercase().endsWith(".gguf")) return@withContext "$name isn't a .gguf file. Brains have to be GGUF."
        val target = File(store.downloadDir, name.replace(Regex("[^\\w.\\-]"), "_"))
        if (target.exists()) return@withContext "There's already a model called ${target.name}."
        val part = File(target.path + ".part")
        try {
          val input = resolver.openInputStream(uri) ?: return@withContext "The file couldn't be opened."
          input.use { source ->
            val head = ByteArray(4)
            if (source.read(head) != 4 || String(head) != "GGUF") return@withContext "$name doesn't start like a GGUF file, so it wasn't copied."
            part.outputStream().use { sink ->
              sink.write(head)
              val buffer = ByteArray(1 shl 20)
              var copied = 4L
              while (true) {
                val read = source.read(buffer)
                if (read < 0) break
                sink.write(buffer, 0, read)
                copied += read
                _brainFileMessage.value = "Copying $name… ${copied / 1_048_576} MB"
              }
            }
          }
          if (!part.renameTo(target)) return@withContext "The copy couldn't be finished."
          "Added ${target.name}. Tap Use next to it."
        } catch (e: IOException) {
          part.delete()
          "Couldn't copy $name: ${e.message}"
        }
      }
      refreshModels()
    }
  }

  /** Where Record my voice is: which recording, testing, or the result to save. */
  private val _wakeTuning = MutableStateFlow<String?>(null)
  val wakeTuning: StateFlow<String?> = _wakeTuning.asStateFlow()
  private var wakeResult: WakeCalibration.Result? = null
  val canSaveWakeTuning get() = wakeResult?.spellings?.isNotEmpty() == true

  /** Records the user saying the wake phrase 3 times, then tunes the wake model on those recordings. */
  fun tuneWake() {
    viewModelScope.launch {
      wakeResult = null
      voice.stop()
      try {
        val phrase = settings.wakePhrase.value
        val clips = (1..WAKE_CLIPS).map { take ->
          _wakeTuning.value = "Get ready…"
          delay(WAKE_PAUSE_MS)
          _wakeTuning.value = "Say \"$phrase\" after the beep ($take of $WAKE_CLIPS)"
          beep()
          voice.recordClip(WAKE_CLIP_MS)
        }
        _wakeTuning.value = "Testing your recordings…"
        val result = voice.calibrateWake(clips)
        wakeResult = result
        _wakeTuning.value = if (result.spellings.isEmpty()) {
          "It didn't catch you in any recording. Try again a little louder, or pick a phrase with clearer sounds."
        } else {
          "Caught you in ${result.caught} of ${result.clips} recordings, with " +
            result.spellings.joinToString(" and ") { "\"${it.pieces.joinToString("").replace("▁", " ").trim().lowercase()}\"" } +
            ". Save to use this."
        }
      } catch (e: IllegalStateException) {
        _wakeTuning.value = "Couldn't record: ${e.message}"
      }
    }
  }

  private suspend fun beep() {
    val tone = android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, BEEP_VOLUME)
    tone.startTone(android.media.ToneGenerator.TONE_PROP_BEEP, BEEP_MS)
    delay(BEEP_MS + 50L)
    tone.release()
  }

  fun saveWakeTuning() {
    val result = wakeResult ?: return
    settings.setCalibratedWakeKeywords(result.keywords(settings.wakePhrase.value.uppercase().replace(Regex("[^A-Z0-9]+"), "_").trim('_')))
    _wakeTuning.value = "Saved. It now listens for you this way."
    wakeResult = null
    voice.restartIfOn()
  }

  /** Sets the wake phrase if the chosen wake model can spell it. Returns a problem, or null when set. */
  fun setWakePhrase(phrase: String): String? {
    val clean = phrase.trim().replace(Regex("\\s+"), " ")
    if (clean.split(' ').size < 2) return "Use two words or more, like Hey Rodeai: one word wakes it by mistake too often."
    val own = CustomSpeechModels.inSlot(SpeechSlot.WAKE_WORD).firstOrNull { it.id == settings.wakeModelId.value }
    val tokens = own?.let { File(it.folder, "tokens.txt") } ?: File(voice.speechRoot, "${SpeechCatalog.WAKE_WORD.installedAs}/tokens.txt")
    if (!tokens.isFile) return "Download the wake-word model first."
    if (WakeTokens.split(clean, WakeTokens.read(tokens)) == null) return "\"$clean\" can't be spelt with this wake model's sounds."
    settings.setWakePhrase(clean)
    voice.restartIfOn()
    return null
  }

  fun removeCustomSpeech(model: CustomSpeechModel) {
    viewModelScope.launch {
      if (settings.voiceId.value == model.id) chooseVoice(VoiceOptions.byId(null).id)
      if (settings.listenId.value == model.id) chooseListen(ListenOptions.byId(null).id)
      if (settings.wakeModelId.value == model.id) chooseWakeModel(null)
      if (settings.detectorModelId.value == model.id) chooseDetector(null)
      withContext(Dispatchers.IO) {
        model.folder.deleteRecursively()
        CustomSpeechModels.refresh(voice.speechRoot)
      }
      _customSpeech.value = CustomSpeechModels.found
      _customSpeechMessage.value = "Removed ${model.name}."
    }
  }

  /** Every Android setting Shizuku can read, as namespace, name and value. */
  suspend fun readPhoneSettings(): List<PhoneSettingEntry> = buildList {
    for (namespace in PhoneSettingEntry.NAMESPACES) {
      val result = ShizukuShell.run(getApplication(), "settings", "list", namespace)
      if (result.exitCode != 0) throw IOException("settings list $namespace failed: ${result.output.take(200)}")
      result.output.lineSequence().mapNotNull { PhoneSettingEntry.parse(namespace, it) }.forEach(::add)
    }
  }

  /** A setting picked under Phone settings, ready to become an action in the editor. */
  val actionFromSetting = MutableStateFlow<CustomTool?>(null)

  fun makeActionFrom(entry: PhoneSettingEntry) {
    val key = entry.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(MAX_ACTION_NAME_CHARS)
    actionFromSetting.value = CustomTool(
      name = "set_$key",
      description = "Sets the Android setting ${entry.name} (${entry.namespace}). It was ${entry.value.ifEmpty { "empty" }} when this action was made.",
      action = CustomAction.SHELL,
      template = "settings put ${entry.namespace} ${entry.name} {value}",
      params = listOf(CustomParam("value", "The new value, like ${entry.value.ifEmpty { "1" }}")),
    )
  }

  val actionLog = (app as CompanionApp).actionLog.entries

  fun clearLog() = companionApp.actionLog.clear()

  /** Saves the whole log as plain text to [uri]. Returns what happened. */
  fun exportLog(uri: Uri): String = try {
    val entries = companionApp.actionLog.entries.value
    getApplication<Application>().contentResolver.openOutputStream(uri, "wt")?.bufferedWriter()?.use { it.write(ActionLog.asText(entries)) }
      ?.let { "Saved ${entries.size} entries." } ?: "The file couldn't be written."
  } catch (e: IOException) {
    "The file couldn't be written: ${e.message}"
  }

  /** Sets a logged setting back to what it was before that change. Returns what happened, in words. */
  suspend fun putBack(entry: LogEntry): String =
    withContext(LogPlace(conversation.chatId, entry.requestId, entry.parentId, "put back")) { putBackHere(entry) }

  private suspend fun putBackHere(entry: LogEntry): String {
    val namespace = entry.namespace ?: return "This entry isn't a setting change."
    val key = entry.key ?: return "This entry isn't a setting change."
    val before = entry.before ?: return "The old value wasn't recorded."
    val command = if (before == "null") listOf("settings", "delete", namespace, key) else listOf("settings", "put", namespace, key, before)
    val verdict = shellRunner.verdict(command)
    if (verdict.risk == ShellRisk.BLOCKED) return "Not put back: ${verdict.reason}"
    return try {
      val result = ShizukuShell.run(getApplication(), *command.toTypedArray())
      if (result.exitCode != 0) return "Not put back: ${result.output.trim().take(200)}"
      val now = ShizukuShell.run(getApplication(), "settings", "get", namespace, key).output.trim()
      if (now == before) "$key is back to $before." else "Android kept $key at $now."
    } catch (e: ToolFailure) {
      e.message ?: "Shizuku couldn't run it."
    }
  }

  private val vaultConnector get() = connectors.all.filterIsInstance<VaultConnector>().first()

  /** The memory note as it is now, or null when it hasn't been read yet. */
  private val _memoryText = MutableStateFlow<String?>(null)
  val memoryText: StateFlow<String?> = _memoryText.asStateFlow()

  fun loadMemory() {
    viewModelScope.launch {
      _memoryText.value = try {
        vaultConnector.memoryText()
      } catch (e: IOException) {
        "Couldn't read the memory note: ${e.message}"
      }
    }
  }

  /** Saves the memory note from the Memory screen. Returns an error, or null when saved. */
  suspend fun saveMemory(text: String, what: String): String? = try {
    val before = vaultConnector.memoryText()
    vaultConnector.writeMemory(text)
    val after = vaultConnector.memoryText()
    _memoryText.value = after
    val (removed, added) = VaultConnector.lineChanges(before, after.orEmpty())
    companionApp.actionLog.add(
      LogEntry(
        System.currentTimeMillis(), LogKind.CHANGE, "Memory screen", "memory_edit", what, "Saved the memory note.",
        changes = before != after, before = removed, after = added, chatId = conversation.chatId,
      ),
    )
    null
  } catch (e: ToolFailure) {
    e.message
  } catch (e: IOException) {
    e.message ?: "The memory note couldn't be saved."
  }

  suspend fun deleteMemoryLine(line: MemoryNote.Line): String? {
    val text = _memoryText.value ?: return "The memory note isn't loaded."
    val kept = text.lines().filterNot { it.trimEnd() == "- ${line.text}" }.joinToString("\n")
    return saveMemory(kept, "Deleted: ${line.text}")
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
