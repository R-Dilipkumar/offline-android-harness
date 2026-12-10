package io.github.rdilipkumar.companion.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.connectors.phone.ShizukuState

private enum class Need(val missing: String) {
  NOTHING(""),
  NOTES_FOLDER("Needs a notes folder"),
  SCREEN_CONTROL("Needs screen control"),
  SHIZUKU("Needs Shizuku"),
}

private const val PANEL = "panel"

private class Ability(val name: String, val switchId: String, val need: Need)

private class AbilityGroup(val title: String, val description: String, val abilities: List<Ability>)

private val groups = listOf(
  AbilityGroup(
    "On its own",
    "Works with no extra permission.",
    listOf(
      Ability("Open apps, web searches and settings pages", "apps", Need.NOTHING),
      Ability("Set timers and alarms", "apps", Need.NOTHING),
      Ability("Volume, music controls and the flashlight", "phone", Need.NOTHING),
      Ability("Lists, notes, facts and a daily diary in your notes folder", "vault", Need.NOTES_FOLDER),
      Ability("Search what you wrote or told it before", "vault", Need.NOTES_FOLDER),
    ),
  ),
  AbilityGroup(
    "With screen control",
    "Android's accessibility service: it reads the screen as text and acts on it. Nothing it reads leaves the phone.",
    listOf(
      Ability("Read what's on the screen", "screen", Need.SCREEN_CONTROL),
      Ability("Tap, type and scroll in any app", "screen", Need.SCREEN_CONTROL),
      Ability("Back, home, recent apps, notifications and quick settings", "screen", Need.SCREEN_CONTROL),
      Ability("Floating chat bubble over other apps", PANEL, Need.SCREEN_CONTROL),
    ),
  ),
  AbilityGroup(
    "With Shizuku",
    "The same access as adb, without rooting the phone. Shizuku stops at every restart; start it again in its app.",
    listOf(
      Ability("Do Not Disturb, Wi-Fi, Bluetooth, mobile data and airplane mode", "phone", Need.SHIZUKU),
      Ability("Dark mode, auto-rotate, location, brightness, battery saver and screen timeout", "phone", Need.SHIZUKU),
      Ability("Fully close apps", "phone", Need.SHIZUKU),
      Ability("Shell commands (power feature; risky ones ask first)", "shell", Need.SHIZUKU),
    ),
  ),
)

@Composable
fun AbilitiesScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier) {
  val connectorChoices by viewModel.settings.connectorChoices.collectAsStateWithLifecycle()
  val vaultUri by viewModel.settings.vaultUri.collectAsStateWithLifecycle()
  val screenControl by viewModel.screenControl.collectAsStateWithLifecycle()
  val panelOn by viewModel.settings.panelOn.collectAsStateWithLifecycle()
  val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()

  LifecycleResumeEffect(Unit) {
    viewModel.refreshShizuku()
    onPauseOrDispose {}
  }

  fun isSwitchedOn(switchId: String): Boolean =
    if (switchId == PANEL) {
      panelOn
    } else {
      viewModel.connectors.all.firstOrNull { it.id == switchId }?.let { connectorChoices[it.id] ?: it.onByDefault } == true
    }

  fun isMet(need: Need): Boolean = when (need) {
    Need.NOTHING -> true
    Need.NOTES_FOLDER -> vaultUri != null
    Need.SCREEN_CONTROL -> screenControl != null
    Need.SHIZUKU -> shizuku == ShizukuState.READY
  }

  fun status(ability: Ability): String = when {
    !isSwitchedOn(ability.switchId) -> "Off in Settings"
    !isMet(ability.need) -> ability.need.missing
    else -> "Ready"
  }

  val all = groups.flatMap { it.abilities }
  val ready = all.count { status(it) == "Ready" }
  Column(
    modifier.verticalScroll(rememberScrollState()).padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    Text(
      "What it can do on this phone right now: $ready of ${all.size} ready. It checks this itself each time you open " +
        "this tab, and the model is told only about the tools that are on (Settings shows exactly what it's told).",
    )
    groups.forEach { group ->
      SectionTitle(group.title, group.description)
      Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          group.abilities.forEach { ability ->
            val status = status(ability)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(ability.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
              Text(
                status,
                style = MaterialTheme.typography.labelMedium,
                color = if (status == "Ready") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}
