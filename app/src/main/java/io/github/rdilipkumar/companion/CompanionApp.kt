package io.github.rdilipkumar.companion

import android.Manifest
import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import io.github.rdilipkumar.companion.agent.BrainState
import io.github.rdilipkumar.companion.agent.Approvals
import io.github.rdilipkumar.companion.agent.Conversation
import io.github.rdilipkumar.companion.agent.tools.Connectors
import io.github.rdilipkumar.companion.agent.tools.ToolCall
import io.github.rdilipkumar.companion.connectors.apps.AppsConnector
import io.github.rdilipkumar.companion.connectors.phone.PhoneConnector
import io.github.rdilipkumar.companion.connectors.phone.ShizukuShell
import io.github.rdilipkumar.companion.connectors.screen.ScreenConnector
import io.github.rdilipkumar.companion.connectors.screen.ScreenService
import io.github.rdilipkumar.companion.connectors.shell.ShellConnector
import io.github.rdilipkumar.companion.connectors.vault.FtsVaultSearch
import io.github.rdilipkumar.companion.connectors.vault.SafVaultFiles
import io.github.rdilipkumar.companion.connectors.vault.VaultConnector
import io.github.rdilipkumar.companion.settings.AppSettings
import io.github.rdilipkumar.companion.ui.panel.FloatingPanel
import io.github.rdilipkumar.companion.voice.VoiceLoop
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Holds what must outlive any one screen: the screens and the voice service share these. */
class CompanionApp : Application() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

  val settings by lazy { AppSettings(this) }
  val approvals = Approvals(shouldAsk = { settings.askFirst.value })
  val connectors by lazy {
    Connectors(
      listOf(
        AppsConnector(
          this,
          canOpenFromBackground = { ScreenService.current.value != null },
          waitForApp = { appPackage -> ScreenService.current.value?.waitForApp(appPackage) ?: true },
        ),
        VaultConnector(
          openVault = { settings.vaultUri.value?.let { SafVaultFiles(contentResolver, Uri.parse(it)) } },
          search = FtsVaultSearch(File(filesDir, "memory-index.db")),
        ),
        PhoneConnector(this),
        ShellConnector(this, approvals),
        ScreenConnector(approvals),
      ),
      settings,
    )
  }
  val conversation by lazy { Conversation(this, settings, connectors, approvals, scope) }
  val voice by lazy { VoiceLoop(this, conversation, settings, scope) }
  val panel by lazy { FloatingPanel(this) }

  override fun onCreate() {
    super.onCreate()
    scope.launch {
      ScreenService.current.collect { service ->
        service?.showTouches = { settings.showTouches.value }
        panel.attach(service)
      }
    }
    scope.launch { settings.panelOn.collect { panel.setWanted(it) } }
    scope.launch { approvals.pending.collect { if (it != null) panel.showQuestion() } }
    if (BuildConfig.DEBUG) listenForTestCommands()
  }

  private fun listenForTestCommands() {
    val receiver = object : BroadcastReceiver() {
      override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra("prompt")?.let { prompt ->
          scope.launch {
            conversation.brain.first { it is BrainState.Ready }
            conversation.writing.first { !it }
            conversation.send(prompt)
          }
        }
        if (intent.hasExtra("approve")) approvals.pending.value?.let { approvals.answer(it.id, intent.getBooleanExtra("approve", false)) }
        when (intent.getStringExtra("panel")) {
          "open" -> panel.expand()
          "close" -> panel.collapse()
        }
        if (intent.getBooleanExtra("stop", false)) conversation.stopReply()
        if (intent.hasExtra("ask_first")) settings.setAskFirst(intent.getBooleanExtra("ask_first", true))
        intent.getStringExtra("ask")?.let { question ->
          scope.launch { Log.i("Companion", "Test question answered: ${approvals.ask(question)}") }
        }
        if (intent.getBooleanExtra("shizuku_allow", false)) {
          ShizukuShell.requestAllow { granted -> Log.i("Companion", "Shizuku allowed: $granted") }
        }
        intent.getStringExtra("tool")?.let { name ->
          val arguments = intent.extras?.keySet().orEmpty()
            .filter { it.startsWith(TOOL_ARGUMENT_PREFIX) }
            .associate { it.removePrefix(TOOL_ARGUMENT_PREFIX) to intent.getStringExtra(it) }
          scope.launch { Log.i("Companion", "Test tool $name $arguments: ${conversation.runToolForTest(ToolCall(name, arguments))}") }
        }
        intent.getStringExtra("connector")?.split(":")?.takeIf { it.size == 2 }?.let { (id, on) ->
          on.toBooleanStrictOrNull()?.let { settings.setConnectorOn(id, it) }
          conversation.refreshSystemPrompt()
        }
      }
    }
    ContextCompat.registerReceiver(
      this,
      receiver,
      IntentFilter(TEST_ACTION),
      Manifest.permission.DUMP,
      null,
      ContextCompat.RECEIVER_EXPORTED,
    )
  }

  private companion object {
    const val TEST_ACTION = "io.github.rdilipkumar.companion.TEST"
    const val TOOL_ARGUMENT_PREFIX = "arg_"
  }
}
