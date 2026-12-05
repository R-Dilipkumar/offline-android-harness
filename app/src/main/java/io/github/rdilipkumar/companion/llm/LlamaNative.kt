package io.github.rdilipkumar.companion.llm

/** The JNI layer in cpp/companion_jni.cpp. Use it through [LlamaEngine], which keeps all calls on one thread. */
object LlamaNative {
  init {
    System.loadLibrary("companion")
  }

  external fun initBackend(nativeLibDir: String)

  external fun systemInfo(): String

  /** Returns a session handle. Throws IllegalStateException with the reason if the file can't be loaded. */
  external fun loadModel(path: String, contextTokens: Int, threads: Int, batchTokens: Int): Long

  external fun freeModel(handle: Long)

  external fun countTokens(handle: Long, text: String): Int

  /** Returns how many prompt tokens are already in the model's memory. */
  external fun beginTurn(handle: Long, prompt: String, temperature: Float, topK: Int, topP: Float, seed: Int): Int

  /** Reads one batch of the prompt. Returns the tokens left to read. */
  external fun readPrompt(handle: Long): Int

  /** Returns the next UTF-8 bytes of the reply (may be empty), or null when the reply has ended. */
  external fun nextPiece(handle: Long): ByteArray?

  external fun saveState(handle: Long, path: String)

  /** Returns false if the file can't be used. */
  external fun loadState(handle: Long, path: String): Boolean
}
