package io.github.rdilipkumar.companion.models

import android.app.ApplicationExitInfo

/** Why a native load (a model, the speech models) didn't finish last time, from Android's record of how the app ended. */
enum class LoadStop(val blocksAutoLoad: Boolean) {
  /** The load itself crashed the app: loading it again by itself could crash it every time. */
  CRASHED(true),

  /** The app froze while loading. */
  FROZE(true),

  /** Android closed the app to free memory: loading the same model again may run out again. */
  OUT_OF_MEMORY(true),

  /** Android kept no reason. */
  UNKNOWN(true),

  /** Closed from outside (an update, a force stop, the phone's memory manager): not the load's fault. */
  STOPPED(false),
}

object LoadStops {
  private const val SIGKILL = 9

  fun classify(reason: Int?, status: Int): LoadStop = when (reason) {
    null, ApplicationExitInfo.REASON_UNKNOWN -> LoadStop.UNKNOWN
    ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> LoadStop.CRASHED
    ApplicationExitInfo.REASON_ANR -> LoadStop.FROZE
    ApplicationExitInfo.REASON_LOW_MEMORY -> LoadStop.OUT_OF_MEMORY
    ApplicationExitInfo.REASON_SIGNALED -> if (status == SIGKILL) LoadStop.STOPPED else LoadStop.CRASHED
    else -> LoadStop.STOPPED
  }

  /** What to tell the user about [what] (like "gemma-4-E4B.gguf"); null when it simply loads again. */
  fun message(stop: LoadStop, what: String): String? = when (stop) {
    LoadStop.CRASHED -> "$what crashed the app while loading last time, so it wasn't loaded again. Choose it in Models to try again."
    LoadStop.FROZE -> "The app froze while loading $what last time, so it wasn't loaded again. Choose it in Models to try again."
    LoadStop.OUT_OF_MEMORY -> "Android closed the app to free memory while $what was loading. Close other apps or pick a smaller model, then choose it in Models."
    LoadStop.UNKNOWN -> "The app stopped while loading $what last time and Android didn't say why, so it wasn't loaded again. Choose it in Models to try again."
    LoadStop.STOPPED -> null
  }
}
