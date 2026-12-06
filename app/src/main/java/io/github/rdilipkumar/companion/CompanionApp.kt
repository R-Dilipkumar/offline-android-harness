package io.github.rdilipkumar.companion

import android.app.Application
import io.github.rdilipkumar.companion.agent.Conversation
import io.github.rdilipkumar.companion.agent.tools.Connectors
import io.github.rdilipkumar.companion.connectors.apps.AppsConnector
import io.github.rdilipkumar.companion.settings.AppSettings
import io.github.rdilipkumar.companion.voice.VoiceLoop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Holds what must outlive any one screen: the screens and the voice service share these. */
class CompanionApp : Application() {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

  val settings by lazy { AppSettings(this) }
  val connectors by lazy { Connectors(listOf(AppsConnector(this)), settings) }
  val conversation by lazy { Conversation(this, settings, connectors, scope) }
  val voice by lazy { VoiceLoop(this, conversation, settings, scope) }
}
