package io.github.rdilipkumar.companion.agent

import android.app.Application
import android.app.KeyguardManager
import android.util.Log
import io.github.rdilipkumar.companion.BuildConfig
import io.github.rdilipkumar.companion.agent.tools.Connectors
import io.github.rdilipkumar.companion.agent.tools.GemmaToolFormat
import io.github.rdilipkumar.companion.agent.tools.Risk
import io.github.rdilipkumar.companion.agent.tools.Tool
import io.github.rdilipkumar.companion.agent.tools.ToolArguments
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.agent.tools.ToolCallFormatException
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import io.github.rdilipkumar.companion.agent.tools.ToolInputException
import io.github.rdilipkumar.companion.agent.tools.ToolResults
import io.github.rdilipkumar.companion.llm.CONTEXT_TOKENS
import io.github.rdilipkumar.companion.llm.LlamaEngine
import io.github.rdilipkumar.companion.llm.TurnStats
import io.github.rdilipkumar.companion.models.LocalModel
import io.github.rdilipkumar.companion.models.ModelStore
import io.github.rdilipkumar.companion.settings.AppSettings
import io.github.rdilipkumar.companion.voice.options.RealSoundsFeeling
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.transformWhile
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private const val TAG = "Companion"

// A short reply is the point of a spoken chat; this only stops a runaway one.
private const val MAX_REPLY_TOKENS = 512

data class ChatLine(
  val id: Long,
  val fromUser: Boolean,
  val text: String,
  val note: String? = null,
  val toolUses: List<GemmaPrompt.ToolUse> = emptyList(),
)

sealed interface BrainState {
  data object NoModel : BrainState
  data class Loading(val name: String) : BrainState
  data class Ready(val name: String) : BrainState
  data class Failed(val message: String) : BrainState
}

/** The model and the chat. Lives as long as the app does, so typing and talking share one conversation. */
class Conversation(
  app: Application,
  private val settings: AppSettings,
  private val connectors: Connectors,
  private val approvals: Approvals,
  private val scope: CoroutineScope,
) {
  val store = ModelStore(app)
  private val engine = LlamaEngine(app.applicationInfo.nativeLibraryDir)
  private val cacheDir = app.cacheDir
  private val keyguard = app.getSystemService(KeyguardManager::class.java)
  @Volatile private var replyJob: Job? = null
  private val nextLineId = AtomicLong()
  private val oneReplyAtATime = Mutex()

  private val _lines = MutableStateFlow<List<ChatLine>>(emptyList())
  val lines: StateFlow<List<ChatLine>> = _lines.asStateFlow()

  private val _brain = MutableStateFlow<BrainState>(BrainState.NoModel)
  val brain: StateFlow<BrainState> = _brain.asStateFlow()

  private val _writing = MutableStateFlow(false)
  val writing: StateFlow<Boolean> = _writing.asStateFlow()

  private val _localModels = MutableStateFlow<List<LocalModel>>(emptyList())
  val localModels: StateFlow<List<LocalModel>> = _localModels.asStateFlow()

  private val _selectedPath = MutableStateFlow(store.selectedPath)
  val selectedPath: StateFlow<String?> = _selectedPath.asStateFlow()

  private var loadJob: Job? = null
  private var typedReplyJob: Job? = null
  private var preparedPrefix: String? = null
  private var promptAdditions = ""
  private var crashedThisRun = false

  init {
    _localModels.value = store.listModels()
    val crashed = store.takeCrashedPath()
    if (crashed != null) {
      Log.e(TAG, "Loading $crashed crashed the app last time, so it won't load by itself")
      crashedThisRun = true
      _selectedPath.value = null
      _brain.value = BrainState.Failed(
        "${File(crashed).name} crashed the app while loading, so it wasn't loaded this time. Choose it in Models to try again.",
      )
    } else {
      refreshModels()
      if (loadJob == null) loadSelected()
    }
  }

  private fun systemPrompt(tools: List<Tool>): String = AgentPrompts.system(
    withTools = tools.isNotEmpty(),
    extraHint = if (settings.realSoundsActive) RealSoundsFeeling.PROMPT_HINT else "",
    additions = promptAdditions,
    customToolInstructions = settings.customInstructions.value,
  )

  private fun currentPrefix(): String {
    val tools = connectors.enabledTools()
    return GemmaPrompt.prefix(systemPrompt(tools), tools.map { it.spec })
  }

  /** Looks for model files again. With nothing chosen yet, the first one found gets used: no need to pick from a list of one. */
  fun refreshModels() {
    _localModels.value = store.listModels()
    if (store.selectedPath == null && !crashedThisRun) {
      val first = _localModels.value.firstOrNull { "abliterated" in it.name } ?: _localModels.value.firstOrNull()
      first?.let { chooseModel(it.path) }
    }
  }

  /** A setting changed what the model is told: get the new instructions ready. */
  fun refreshSystemPrompt() {
    val model = _localModels.value.firstOrNull { it.path == store.selectedPath } ?: return
    if (_brain.value !is BrainState.Ready) return
    scope.launch {
      oneReplyAtATime.withLock {
        promptAdditions = connectors.promptAdditions()
        val prefix = currentPrefix()
        if (prefix == preparedPrefix) return@withLock
        val stateFile = stateFileFor(model, prefix)
        deleteOtherStateFiles(stateFile)
        engine.preparePrefix(prefix, stateFile)
        preparedPrefix = prefix
      }
    }
  }

  fun chooseModel(path: String) {
    store.selectedPath = path
    _selectedPath.value = path
    loadSelected()
  }

  private fun loadSelected() {
    val path = store.selectedPath
    val model = _localModels.value.firstOrNull { it.path == path }
    if (model == null) {
      if (path != null) Log.w(TAG, "The chosen model is no longer there: $path")
      _brain.value = BrainState.NoModel
      return
    }
    val previousLoad = loadJob
    val previousReply = typedReplyJob
    loadJob = scope.launch {
      previousReply?.cancelAndJoin()
      previousLoad?.cancelAndJoin()
      _brain.value = BrainState.Loading(model.name)
      store.beginNativeLoad(model.path)
      try {
        engine.load(model.path)
        promptAdditions = connectors.promptAdditions()
        val prefix = currentPrefix()
        val stateFile = stateFileFor(model, prefix)
        deleteOtherStateFiles(stateFile)
        engine.preparePrefix(prefix, stateFile)
        preparedPrefix = prefix
        _brain.value = BrainState.Ready(model.name)
      } catch (e: CancellationException) {
        throw e  // a kind of IllegalStateException, and not a failure
      } catch (e: IllegalStateException) {
        Log.e(TAG, "Could not load ${model.path}", e)
        _brain.value = BrainState.Failed(e.message ?: "Could not load ${model.name}")
      } finally {
        store.endNativeLoad()
      }
    }
  }

  // The saved memory is only good for the same model file, prefix and memory size.
  private fun stateFileFor(model: LocalModel, prefix: String): File {
    val key = "${model.path}|${model.sizeBytes}|$CONTEXT_TOKENS|$prefix"
    val hash = MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(8).joinToString("") { "%02x".format(it) }
    return File(cacheDir, "prefix-$hash.state")
  }

  private fun deleteOtherStateFiles(current: File) {
    cacheDir.listFiles { file -> file.name.startsWith("prefix-") && file.name != current.name }?.forEach { it.delete() }
  }

  /** A typed message: the reply shows up in [lines]. */
  fun send(text: String) {
    val message = text.trim()
    if (message.isEmpty() || _writing.value || _brain.value !is BrainState.Ready) return
    typedReplyJob = scope.launch { ask(message) }
  }

  fun stopTypedReply() {
    typedReplyJob?.cancel()
  }

  fun stopReply() {
    replyJob?.cancel()
  }

  /**
   * Adds [message] to the chat and writes the reply, passing each bit to [onPiece] as it comes.
   * Returns when the reply has ended. Cancel the caller to stop it.
   */
  suspend fun ask(message: String, onPiece: (String) -> Unit = {}) = oneReplyAtATime.withLock {
    val history = _lines.value
      .filter { it.text.isNotBlank() || it.toolUses.isNotEmpty() }
      .map { line ->
        val uses = line.toolUses.map { it.copy(result = ToolResults.forHistory(it.result)) }
        GemmaPrompt.Turn(if (line.fromUser) GemmaPrompt.Role.USER else GemmaPrompt.Role.MODEL, line.text, uses)
      }
    val replyId = nextLineId.incrementAndGet()
    _lines.update {
      it + ChatLine(nextLineId.incrementAndGet(), fromUser = true, text = message) + ChatLine(replyId, fromUser = false, text = "")
    }
    _writing.value = true
    var firstStats: TurnStats? = null
    val tools = connectors.enabledTools()
    val turns = history + GemmaPrompt.Turn(GemmaPrompt.Role.USER, message)
    val toolUses = mutableListOf<GemmaPrompt.ToolUse>()
    val maxSteps = settings.maxToolSteps.value
    replyJob = currentCoroutineContext()[Job]
    try {
      connectors.replyStarted()
      connectors.requestContext().forEach { use ->
        toolUses += use
        updateLine(replyId) { it.copy(toolUses = it.toolUses + use) }
      }
      val toolNames = tools.map { it.spec.name }
      var callOpening = ""
      var promiseRetried = false
      for (step in 0..maxSteps) {
        val textBefore = _lines.value.firstOrNull { it.id == replyId }?.text.orEmpty()
        val reader = ReplyReader(toolNames)
        reader.add(callOpening)
        val prompt = fitToMemory(turns, tools, toolUses) + callOpening
        val show: (String) -> Unit = { fresh ->
          if (fresh.isNotEmpty()) {
            updateLine(replyId) { it.copy(text = it.text + fresh) }
            onPiece(fresh)
          }
        }
        engine.generate(prompt, MAX_REPLY_TOKENS, settings.temperature.value) { if (firstStats == null) firstStats = it }
          .transformWhile { piece ->
            emit(reader.add(piece))
            !reader.callFinished
          }
          .collect { show(it) }
        callOpening = ""
        if (!reader.callStarted) {
          val plainCall = reader.plainCallName()
          if (plainCall != null && step < maxSteps) {
            Log.i(TAG, "The model wrote $plainCall as plain text: asking again with the call opened for it")
            callOpening = "${GemmaToolFormat.CALL_START}call:$plainCall{"
            continue
          }
          val acted = toolUses.any { use -> tools.firstOrNull { it.spec.name == use.call.name }?.spec?.risk != Risk.READ }
          val mayRetryPromise = !promiseRetried && step < maxSteps && !acted && '?' !in message
          if (mayRetryPromise && Promises.isPromise(reader.visibleText())) {
            Log.i(TAG, "The model said it would act but made no tool call: asking again with a call opened")
            promiseRetried = true
            updateLine(replyId) { it.copy(text = textBefore) }
            callOpening = "${GemmaToolFormat.CALL_START}call:"
            continue
          }
          show(reader.flush())
          break
        }
        val callText = reader.callText() ?: throw ToolCallFormatException("The tool call was cut off because the reply got too long")
        if (step == maxSteps) {
          Log.w(TAG, "Stopped after $maxSteps tool steps")
          updateLine(replyId) { it.copy(note = "Stopped after $maxSteps steps on the phone") }
          break
        }
        val call = GemmaToolFormat.parseCall(callText)
        val use = GemmaPrompt.ToolUse(call, runTool(call, tools))
        toolUses += use
        updateLine(replyId) { it.copy(toolUses = it.toolUses + use) }
      }
      val reply = _lines.value.firstOrNull { it.id == replyId }?.text.orEmpty()
      val actions = toolUses
        .filter { use -> tools.firstOrNull { it.spec.name == use.call.name }?.spec?.risk != Risk.READ }
        .map { ToolResults.forHistory(it.result) }
      val problems = connectors.replyFinished(message, reply, actions)
      if (problems.isNotEmpty()) updateLine(replyId) { it.copy(note = "Error: ${problems.joinToString("; ")}") }
    } catch (e: CancellationException) {
      throw e  // a kind of IllegalStateException, and not a failure
    } catch (e: ToolCallFormatException) {
      Log.e(TAG, "The model's tool call could not be read", e)
      updateLine(replyId) { it.copy(note = "Error: ${e.message}") }
    } catch (e: IllegalStateException) {
      Log.e(TAG, "The reply failed", e)
      updateLine(replyId) { it.copy(note = "Error: ${e.message}") }
    } finally {
      firstStats?.let { s -> updateLine(replyId) { it.copy(note = it.note ?: describe(s)) } }
      Log.i(TAG, "Reply done after ${toolUses.size} tool steps")
      replyJob = null
      _writing.value = false
    }
  }

  fun instructionsForDisplay(): String = currentPrefix()

  /** Debug builds only, from adb: runs one tool with the same checks a reply uses. */
  suspend fun runToolForTest(call: ToolCall): String = runTool(call, connectors.enabledTools())

  private suspend fun runTool(call: ToolCall, tools: List<Tool>): String {
    val tool = tools.firstOrNull { it.spec.name == call.name }
    if (tool == null) {
      Log.w(TAG, "The model asked for a tool that isn't on: ${call.name}")
      return "Error: there is no tool called ${call.name}. The tools you have are: ${tools.joinToString { it.spec.name }}."
    }
    if (tool.spec.risk != Risk.READ && keyguard.isKeyguardLocked) {
      Log.i(TAG, "Refused ${call.name}: the phone is locked")
      return "Error: the phone is locked, so ${call.name} didn't run. Ask the user to unlock the phone first."
    }
    if (tool.spec.risk == Risk.DANGER) {
      val details = call.arguments.entries.joinToString(", ") { "${it.key}: ${it.value}" }
      if (!approvals.ask("Allow ${call.name}${if (details.isEmpty()) "" else " ($details)"}?")) {
        Log.i(TAG, "The user said no to ${call.name} ${call.arguments}")
        return "Error: the user said no, so ${call.name} didn't run."
      }
    }
    return try {
      tool.run(ToolArguments(call.arguments)).also {
        Log.i(TAG, "Tool ${call.name} ${call.arguments}: ${if (BuildConfig.DEBUG) it else it.lineSequence().first()}")
      }
    } catch (e: ToolInputException) {
      Log.w(TAG, "Tool ${call.name} got unusable input ${call.arguments}", e)
      "Error: ${e.message}"
    } catch (e: ToolFailure) {
      Log.w(TAG, "Tool ${call.name} failed with ${call.arguments}", e)
      "Error: ${e.message}"
    }
  }

  private fun updateLine(id: Long, change: (ChatLine) -> ChatLine) {
    _lines.update { lines -> lines.map { if (it.id == id) change(it) else it } }
  }

  // When the chat outgrows the model's memory, drop down to half full in one go: dropping turns
  // makes the model re-read the rest, so doing that only rarely keeps most replies fast.
  private suspend fun fitToMemory(
    turns: List<GemmaPrompt.Turn>,
    tools: List<Tool>,
    unfinishedToolUses: List<GemmaPrompt.ToolUse>,
  ): String {
    var kept = turns
    val system = systemPrompt(tools)
    val specs = tools.map { it.spec }
    var prompt = GemmaPrompt.build(system, kept, specs, unfinishedToolUses)
    if (engine.countTokens(prompt) + MAX_REPLY_TOKENS < CONTEXT_TOKENS) return prompt
    while (kept.size > 1 && engine.countTokens(prompt) > CONTEXT_TOKENS / 2) {
      kept = kept.drop(2.coerceAtMost(kept.size - 1))
      prompt = GemmaPrompt.build(system, kept, specs, unfinishedToolUses)
    }
    Log.i(TAG, "Chat outgrew the model's memory: kept the last ${kept.size} of ${turns.size} turns")
    return prompt
  }

  private fun describe(s: TurnStats): String {
    return s.firstWordMs?.let { "Started replying in %.1f s".format(it / 1000.0) } ?: "Stopped before the first word"
  }
}
