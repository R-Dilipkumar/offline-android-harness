package io.github.rdilipkumar.companion.llm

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

// Measured on the POCO X7 Pro (bench/results): 4 threads beat 6 and 8, and a 32-token batch read the
// prompt 2.5x faster than the default 512.
private const val THREADS = 4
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
    handle = LlamaNative.loadModel(modelPath, CONTEXT_TOKENS, THREADS, BATCH_TOKENS)
    Log.i(TAG, "Loaded $modelPath in ${System.currentTimeMillis() - startMs} ms")
  }

  /**
   * Gets [prefix] (the part of the prompt that doesn't change) into the model's memory: from
   * [stateFile] if it's there, otherwise by reading it, then saving it for the next app start.
   */
  suspend fun preparePrefix(prefix: String, stateFile: File) = withContext(dispatcher) {
    val startMs = System.currentTimeMillis()
    if (stateFile.exists()) {
      if (LlamaNative.loadState(handle, stateFile.path)) {
        Log.i(TAG, "Prefix restored from ${stateFile.name} (${stateFile.length()} bytes) in ${System.currentTimeMillis() - startMs} ms")
        return@withContext
      }
      Log.w(TAG, "Could not use ${stateFile.name}, reading the prefix again")
      stateFile.delete()
    }
    LlamaNative.beginTurn(handle, prefix, DEFAULT_TEMPERATURE, TOP_K, TOP_P, 0)
    while (LlamaNative.readPrompt(handle) > 0) {
      currentCoroutineContext().ensureActive()
    }
    val readMs = System.currentTimeMillis() - startMs
    LlamaNative.saveState(handle, stateFile.path)
    Log.i(TAG, "Prefix read in $readMs ms, saved ${stateFile.length()} bytes")
  }

  suspend fun countTokens(text: String): Int = withContext(dispatcher) { LlamaNative.countTokens(handle, text) }

  /** Writes a reply as a stream of text. Cancel the collector to stop it. */
  fun generate(prompt: String, maxReplyTokens: Int, temperature: Float, onStats: (TurnStats) -> Unit): Flow<String> = flow {
    val startMs = System.currentTimeMillis()
    val promptTokens = LlamaNative.countTokens(handle, prompt)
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
