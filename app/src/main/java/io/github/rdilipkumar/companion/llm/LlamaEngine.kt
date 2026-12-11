package io.github.rdilipkumar.companion.llm

import android.app.ActivityManager
import android.util.Log
import java.io.File
import java.util.concurrent.Executors
import kotlin.random.Random
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

private const val TAG = "Companion"

// Measured on the POCO X7 Pro (bench/results): writing is fastest on 4 threads, reading the prompt on all 8
// (42 vs 36 tokens/s), and a 32-token batch reads 2x faster than 64 and 2.5x faster than the default 512.
// In the background HyperOS allows only 4 cores, where 8 reading threads crawl, so reading drops to 4 there.
private const val THREADS = 4
private const val PROMPT_THREADS = 8
private const val BACKGROUND_PROMPT_THREADS = 4
private const val BATCH_TOKENS = 32
const val DEFAULT_TEMPERATURE = 0.8f
private const val TOP_K = 64
private const val TOP_P = 0.95f

const val CONTEXT_TOKENS = 8192

/** Speed of one reply. A stopped reply still gets one, with what it managed. */
data class TurnStats(
  val promptTokens: Int,
  val reusedTokens: Int,
  val firstWordMs: Long?,
  val replyTokens: Int,
  val writingTokensPerSec: Double?,
)

/** Runs the model. llama.cpp isn't thread-safe, so every native call happens on this class's one thread. */
class LlamaEngine(nativeLibDir: String) {
  private val executor = Executors.newSingleThreadExecutor { task -> Thread(task, "llama") }
  private val dispatcher = executor.asCoroutineDispatcher()
  private var handle = 0L

  init {
    executor.execute {
      LlamaNative.initBackend(nativeLibDir)
      Log.i(TAG, "llama.cpp: ${LlamaNative.systemInfo()}")
    }
  }

  /** Throws IllegalStateException if the file can't be loaded. */
  suspend fun load(modelPath: String) = withContext(dispatcher) {
    freeCurrent()
    val startMs = System.currentTimeMillis()
    handle = LlamaNative.loadModel(modelPath, CONTEXT_TOKENS, THREADS, PROMPT_THREADS, BATCH_TOKENS)
    Log.i(TAG, "Loaded $modelPath in ${System.currentTimeMillis() - startMs} ms")
  }

  /**
   * Gets [prefix] (the part of the prompt that doesn't change) into the model's memory: from [stateFile] if it's there.
   * Otherwise from [stableFile] plus reading only the rest, or by reading it all; each read part is saved for next time.
   * [onProgress] gets the share read so far, from 0 to 1, while reading.
   */
  suspend fun preparePrefix(prefix: String, stateFile: File, stableStart: String, stableFile: File, onProgress: (Float) -> Unit) =
    withContext(dispatcher) {
      val startMs = System.currentTimeMillis()
      if (restore(stateFile)) {
        Log.i(TAG, "Prefix restored from ${stateFile.name} (${stateFile.length()} bytes) in ${System.currentTimeMillis() - startMs} ms")
        return@withContext
      }
      val total = LlamaNative.countTokens(handle, prefix)
      val stableTokens = if (prefix.startsWith(stableStart) && stableStart.length < prefix.length) LlamaNative.countTokens(handle, stableStart) else 0
      if (stableTokens > 0 && !restore(stableFile)) {
        read(stableStart) { done -> onProgress(done.toFloat() / total) }
        LlamaNative.saveState(handle, stableFile.path)
      }
      val before = if (stableTokens > 0) stableTokens else 0
      val reused = read(prefix) { done -> onProgress((before + done).toFloat() / total) }
      LlamaNative.saveState(handle, stateFile.path)
      Log.i(TAG, "Prefix ready in ${System.currentTimeMillis() - startMs} ms: $total tokens, $reused reused, saved ${stateFile.length()} bytes")
    }

  private fun restore(file: File): Boolean {
    if (!file.exists()) return false
    if (LlamaNative.loadState(handle, file.path)) {
      file.setLastModified(System.currentTimeMillis())
      return true
    }
    Log.w(TAG, "Could not use ${file.name}, reading again")
    file.delete()
    return false
  }

  private fun matchThreadsToCores() {
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    val inFront = state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    val promptThreads = if (inFront) PROMPT_THREADS else BACKGROUND_PROMPT_THREADS
    LlamaNative.setThreads(handle, THREADS, promptThreads)
    Log.i(TAG, "Reading with $promptThreads threads (importance ${state.importance})")
  }

  /** Reads [text] into the model's memory, keeping the start it already has. Returns how many tokens were kept. */
  private suspend fun read(text: String, onRead: (done: Int) -> Unit): Int {
    matchThreadsToCores()
    val reused = LlamaNative.beginTurn(handle, text, DEFAULT_TEMPERATURE, TOP_K, TOP_P, 0)
    val toRead = LlamaNative.countTokens(handle, text) - reused
    while (true) {
      val left = LlamaNative.readPrompt(handle)
      onRead(toRead - left)
      if (left <= 0) break
      currentCoroutineContext().ensureActive()
    }
    return reused
  }

  suspend fun countTokens(text: String): Int = withContext(dispatcher) { LlamaNative.countTokens(handle, text) }

  /** Writes a reply as a stream of text. Cancel the collector to stop it. */
  fun generate(prompt: String, maxReplyTokens: Int, temperature: Float, onStats: (TurnStats) -> Unit): Flow<String> = flow {
    val startMs = System.currentTimeMillis()
    val promptTokens = LlamaNative.countTokens(handle, prompt)
    matchThreadsToCores()
    val reused = LlamaNative.beginTurn(handle, prompt, temperature, TOP_K, TOP_P, Random.nextInt())
    var firstWordMs: Long? = null
    var firstWordAtMs = 0L
    var replyTokens = 0
    try {
      while (LlamaNative.readPrompt(handle) > 0) {
        currentCoroutineContext().ensureActive()
      }
      while (replyTokens < maxReplyTokens) {
        currentCoroutineContext().ensureActive()
        val bytes = LlamaNative.nextPiece(handle) ?: break
        if (replyTokens == 0) {
          firstWordAtMs = System.currentTimeMillis()
          firstWordMs = firstWordAtMs - startMs
        }
        replyTokens++
        if (bytes.isNotEmpty()) emit(String(bytes, Charsets.UTF_8))
      }
    } finally {
      val writingMs = System.currentTimeMillis() - firstWordAtMs
      val speed = if (replyTokens > 1 && writingMs > 0) (replyTokens - 1) * 1000.0 / writingMs else null
      val stats = TurnStats(promptTokens, reused, firstWordMs, replyTokens, speed)
      Log.i(TAG, "Turn: $stats")
      onStats(stats)
    }
  }.flowOn(dispatcher)

  /** Frees the model. The engine can't be used after this. */
  fun close() {
    executor.execute(::freeCurrent)
    executor.shutdown()
  }

  private fun freeCurrent() {
    if (handle != 0L) {
      LlamaNative.freeModel(handle)
      handle = 0L
    }
  }
}
