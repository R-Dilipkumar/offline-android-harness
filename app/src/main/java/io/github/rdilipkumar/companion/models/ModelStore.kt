package io.github.rdilipkumar.companion.models

import android.content.Context
import android.os.Environment
import java.io.File

data class LocalModel(val name: String, val path: String, val sizeBytes: Long)

/** Where model files live, which one is chosen, and the crash marker around loading one. */
class ModelStore(context: Context) {
  private val prefs = context.getSharedPreferences("models", Context.MODE_PRIVATE)

  /** Downloads go here. Needs no permission. */
  val downloadDir: File = File(requireNotNull(context.getExternalFilesDir(null)) { "Shared storage isn't available" }, "models")

  /** The folder you paste your own .gguf files into. Reading it needs "All files access". */
  val pasteDir: File = File(Environment.getExternalStorageDirectory(), "Companion/models")

  fun hasAllFilesAccess(): Boolean = Environment.isExternalStorageManager()

  fun listModels(): List<LocalModel> {
    downloadDir.mkdirs()
    if (hasAllFilesAccess()) pasteDir.mkdirs()
    return listOf(downloadDir, pasteDir)
      .flatMap { it.listFiles()?.toList().orEmpty() }
      .filter { it.isFile && isChatModel(it.name) }
      .map { LocalModel(it.name, it.path, it.length()) }
      .sortedBy { it.name }
  }

  // Helper models in the same folders can't chat.
  private fun isChatModel(fileName: String): Boolean {
    val name = fileName.lowercase()
    return name.endsWith(".gguf") && !name.startsWith("mmproj") && !name.startsWith("mtp-") && !name.contains("embedding")
  }

  var selectedPath: String?
    get() = prefs.getString(KEY_SELECTED, null)
    set(value) {
      prefs.edit().putString(KEY_SELECTED, value).apply()
    }

  // A bad model file can crash native code, which kills the app with nothing to catch. So: mark before
  // loading, clear after. A mark still there at the next start means the load crashed.

  /** Saved before returning, so the mark survives a crash right after. */
  fun beginNativeLoad(path: String) {
    prefs.edit().putString(KEY_LOADING, path).commit()
  }

  fun endNativeLoad() {
    prefs.edit().remove(KEY_LOADING).commit()
  }

  /** Returns the model whose load crashed the app last time, if any, and un-chooses it so it isn't loaded again by itself. */
  fun takeCrashedPath(): String? {
    val crashed = prefs.getString(KEY_LOADING, null) ?: return null
    endNativeLoad()
    if (selectedPath == crashed) selectedPath = null
    return crashed
  }

  fun beginSpeechLoad() {
    prefs.edit().putBoolean(KEY_LOADING_SPEECH, true).commit()
  }

  fun endSpeechLoad() {
    prefs.edit().remove(KEY_LOADING_SPEECH).commit()
  }

  /** Returns true once if loading the speech models crashed the app last time. */
  fun takeSpeechCrash(): Boolean {
    val crashed = prefs.getBoolean(KEY_LOADING_SPEECH, false)
    if (crashed) endSpeechLoad()
    return crashed
  }

  private companion object {
    const val KEY_SELECTED = "selected_path"
    const val KEY_LOADING = "loading_path"
    const val KEY_LOADING_SPEECH = "loading_speech"
  }
}
