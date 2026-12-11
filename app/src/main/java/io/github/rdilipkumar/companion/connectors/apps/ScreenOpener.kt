package io.github.rdilipkumar.companion.connectors.apps

import android.app.ActivityManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import io.github.rdilipkumar.companion.agent.tools.ToolFailure

/** Opens another app's screen, also while this app is in the background when screen control allows it. */
class ScreenOpener(
  private val context: Context,
  private val canOpenFromBackground: () -> Boolean = { false },
  private val waitForApp: suspend (appPackage: String) -> Boolean = { true },
) {
  suspend fun start(intent: Intent, failure: String, expectScreen: Boolean) {
    val inFront = isInFront()
    if (!inFront && !canOpenFromBackground()) {
      throw ToolFailure(
        "Android doesn't let this app open a screen while it's in the background, so it didn't happen. " +
          "The user can come back to the app and ask again, or turn on Screen control in Settings.",
      )
    }
    try {
      context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
      throw ToolFailure(failure, e)
    } catch (e: SecurityException) {
      throw ToolFailure(failure, e)
    }
    if (inFront || !expectScreen) return
    val target = intent.`package`
      ?: context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
    if (target == null || target == ANDROID_PACKAGE) return
    if (!waitForApp(target)) {
      throw ToolFailure(
        "Android didn't bring it to the front, so it may be blocked from opening while this app is in the background. " +
          "The user can open it themselves.",
      )
    }
  }

  private fun isInFront(): Boolean {
    val state = ActivityManager.RunningAppProcessInfo()
    ActivityManager.getMyMemoryState(state)
    return state.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
  }

  private companion object {
    const val ANDROID_PACKAGE = "android"
  }
}
