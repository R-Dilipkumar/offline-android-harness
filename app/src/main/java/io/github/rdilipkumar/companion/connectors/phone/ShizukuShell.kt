package io.github.rdilipkumar.companion.connectors.phone

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import io.github.rdilipkumar.companion.agent.tools.ToolFailure
import java.lang.reflect.InvocationTargetException
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import rikka.shizuku.ShizukuRemoteProcess

enum class ShizukuState { NOT_INSTALLED, NOT_RUNNING, NEEDS_ALLOW, READY }

data class ShellResult(val exitCode: Int, val output: String)

object ShizukuShell {
  const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
  private const val TAG = "Companion"
  private const val REQUEST_CODE = 4107
  private const val RUN_TIMEOUT_S = 15L
  private const val READER_JOIN_MS = 2000L

  private val newProcess by lazy {
    Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
      .apply { isAccessible = true }
  }

  fun state(context: Context): ShizukuState = when {
    !isInstalled(context) -> ShizukuState.NOT_INSTALLED
    !isRunning() -> ShizukuState.NOT_RUNNING
    Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> ShizukuState.NEEDS_ALLOW
    else -> ShizukuState.READY
  }

  fun requestAllow(onDone: (granted: Boolean) -> Unit) {
    if (!isRunning() || Shizuku.shouldShowRequestPermissionRationale()) {
      onDone(false)
      return
    }
    val listener = object : Shizuku.OnRequestPermissionResultListener {
      override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
        if (requestCode != REQUEST_CODE) return
        Shizuku.removeRequestPermissionResultListener(this)
        onDone(grantResult == PackageManager.PERMISSION_GRANTED)
      }
    }
    Shizuku.addRequestPermissionResultListener(listener)
    Shizuku.requestPermission(REQUEST_CODE)
  }

  suspend fun run(context: Context, vararg command: String): ShellResult = withContext(Dispatchers.IO) {
    when (state(context)) {
      ShizukuState.NOT_INSTALLED -> throw ToolFailure("This needs the Shizuku app, which isn't installed. The user can set it up in Settings.")
      ShizukuState.NOT_RUNNING -> throw ToolFailure("This needs Shizuku, which isn't running. The user can start it in the Shizuku app.")
      ShizukuState.NEEDS_ALLOW -> throw ToolFailure("This needs Shizuku, and the user hasn't allowed Companion in it yet. They can do that in Settings.")
      ShizukuState.READY -> Unit
    }
    val process = start(arrayOf(*command))
    var out = ""
    var err = ""
    val outReader = thread(name = "shell-out") { out = process.inputStream.bufferedReader().use { it.readText() } }
    val errReader = thread(name = "shell-err") { err = process.errorStream.bufferedReader().use { it.readText() } }
    if (!process.waitForTimeout(RUN_TIMEOUT_S, TimeUnit.SECONDS)) {
      process.destroy()
      throw ToolFailure("${command.joinToString(" ")} took longer than $RUN_TIMEOUT_S s, so it was stopped.")
    }
    outReader.join(READER_JOIN_MS)
    errReader.join(READER_JOIN_MS)
    val code = process.exitValue()
    if (code != 0) Log.w(TAG, "${command.joinToString(" ")} exited $code: ${err.take(200)}")
    ShellResult(code, if (code == 0) out else err.ifBlank { out })
  }

  private fun start(command: Array<String>): ShizukuRemoteProcess = try {
    newProcess.invoke(null, command, null, null) as ShizukuRemoteProcess
  } catch (e: InvocationTargetException) {
    throw ToolFailure("Shizuku couldn't run ${command.first()}: ${e.targetException.message}", e.targetException)
  } catch (e: ReflectiveOperationException) {
    throw ToolFailure("This Shizuku version can't run commands (${e.javaClass.simpleName}).", e)
  }

  private fun isInstalled(context: Context): Boolean = try {
    context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
    true
  } catch (_: PackageManager.NameNotFoundException) {
    false
  }

  private fun isRunning(): Boolean = try {
    Shizuku.pingBinder() && !Shizuku.isPreV11()
  } catch (e: RuntimeException) {
    Log.w(TAG, "Shizuku didn't answer", e)
    false
  }
}
