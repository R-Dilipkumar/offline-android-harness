package io.github.rdilipkumar.companion.ui

import android.Manifest
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.Composable
import io.github.rdilipkumar.companion.connectors.custom.TermuxRunner
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.connectors.phone.ShizukuState

private enum class Need(val missing: String) {
  NOTHING(""),
  CONTACTS("Needs Contacts access"),
  ALL_FILES("Needs All files access"),
  SCREEN_CONTROL("Needs screen control"),
  SHIZUKU("Needs Shizuku"),
  TERMUX("Needs the Termux app and its permission"),
}

private const val PANEL = "panel"

private class Ability(val name: String, val switchId: String, val need: Need)

private class AbilityGroup(val title: String, val description: String, val abilities: List<Ability>)

private val groups = listOf(
  AbilityGroup(
    "On its own",
    "Works with no extra permission.",
    listOf(
      Ability("Open apps, websites, web searches, settings pages and directions", "apps", Need.NOTHING),
      Ability("Set timers and alarms", "apps", Need.NOTHING),
      Ability("Write an SMS or WhatsApp message, or open the dialer", "messages", Need.NOTHING),
      Ability("Volume, music controls and the flashlight", "phone", Need.NOTHING),
      Ability("Tell the time, and how the phone is: battery, internet, Wi-Fi, Bluetooth, memory and more", "phone", Need.NOTHING),
      Ability("Lists, notes, facts and a diary with one text file per day", "vault", Need.NOTHING),
      Ability("Search what you wrote or told it before", "vault", Need.NOTHING),
    ),
  ),
  AbilityGroup(
    "With a permission",
    "Android asks you once. Nothing leaves the phone.",
    listOf(
      Ability("Find people by name for messages and calls", "messages", Need.CONTACTS),
      Ability("List, read, write and delete files in your storage", "files", Need.ALL_FILES),
      Ability("Your own actions that run Termux commands: bash, python, curl, scripts", "custom", Need.TERMUX),
    ),
  ),
  AbilityGroup(
    "With screen control",
    "Android's accessibility service: it reads the screen as text and acts on it. Nothing it reads leaves the phone.",
    listOf(
      Ability("Read what's on the screen", "screen", Need.SCREEN_CONTROL),
      Ability("Tap, type and scroll in any app", "screen", Need.SCREEN_CONTROL),
      Ability("Back, home, recent apps, notifications, lock screen and screenshots", "screen", Need.SCREEN_CONTROL),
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
      Ability("Read what any setting is set to, even developer options", "phone", Need.SHIZUKU),
      Ability("Your own actions that run shell commands", "custom", Need.SHIZUKU),
      Ability("Shell commands (power feature; risky ones ask first)", "shell", Need.SHIZUKU),
    ),
  ),
)

@Composable
fun AbilitiesScreen(viewModel: CompanionViewModel, modifier: Modifier = Modifier) {
  val context = LocalContext.current
  val connectorChoices by viewModel.settings.connectorChoices.collectAsStateWithLifecycle()
  val vaultUri by viewModel.settings.vaultUri.collectAsStateWithLifecycle()
  val screenControl by viewModel.screenControl.collectAsStateWithLifecycle()
  val panelOn by viewModel.settings.panelOn.collectAsStateWithLifecycle()
  val shizuku by viewModel.shizuku.collectAsStateWithLifecycle()
  val hasContacts by viewModel.hasContacts.collectAsStateWithLifecycle()
  val hasFiles by viewModel.hasFileAccess.collectAsStateWithLifecycle()
  val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshPermissions() }
  val askTermux = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { viewModel.refreshPermissions() }
  val termuxReady by viewModel.termuxReady.collectAsStateWithLifecycle()

  LifecycleResumeEffect(Unit) {
    viewModel.refreshPermissions()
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
    Need.CONTACTS -> hasContacts
    Need.ALL_FILES -> hasFiles
    Need.SCREEN_CONTROL -> screenControl != null
    Need.SHIZUKU -> shizuku == ShizukuState.READY
    Need.TERMUX -> termuxReady
  }

  fun setUp(need: Need) {
    when (need) {
      Need.CONTACTS -> askContacts.launch(Manifest.permission.READ_CONTACTS)
      Need.ALL_FILES -> context.startActivity(
        Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, "package:${context.packageName}".toUri()),
      )
      Need.SCREEN_CONTROL -> openScreenControlSettings(context)
      Need.SHIZUKU -> if (shizuku == ShizukuState.NEEDS_ALLOW) viewModel.allowShizuku() else openShizuku(context)
      Need.TERMUX -> if (viewModel.termuxInstalled()) {
        askTermux.launch(TermuxRunner.PERMISSION)
      } else {
        context.startActivity(Intent(Intent.ACTION_VIEW, "https://f-droid.org/packages/com.termux/".toUri()))
      }
      Need.NOTHING -> Unit
    }
  }

  fun status(ability: Ability): String = when {
    !isSwitchedOn(ability.switchId) -> "Off in Settings"
    !isMet(ability.need) -> ability.need.missing
    else -> "Ready"
  }

  val all = groups.flatMap { it.abilities }
  val ready = all.count { status(it) == "Ready" }
  val c = harness
  Column(modifier.verticalScroll(rememberScrollState())) {
    ScreenHeader("Abilities")
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      SurfaceCard {
        Eyebrow("Ready on this phone")
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("$ready", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
          Text("of ${all.size}", Modifier.padding(bottom = 6.dp), fontSize = 14.sp, color = c.ink2)
        }
        ProgressLine(ready.toFloat() / all.size, color = c.good)
        Text(
          "It checks this itself each time you open this tab. Below, every tool the model can use: switch them on or " +
            "off, try them, or make your own.",
          fontSize = 13.sp,
          lineHeight = 18.sp,
          color = c.ink2,
        )
      }
      groups.forEach { group ->
        SurfaceCard(padded = false) {
          Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(group.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
            Text(group.description, fontSize = 12.sp, lineHeight = 17.sp, color = c.ink2)
          }
          group.abilities.forEach { ability ->
            val state = status(ability)
            ListRow(ability.name) {
              when {
                state == "Ready" -> Pill("Ready", c.goodSoft, c.good)
                isSwitchedOn(ability.switchId) && !isMet(ability.need) -> OutlinedButton(
                  onClick = { setUp(ability.need) },
                  modifier = Modifier.height(40.dp),
                  shape = RoundedCornerShape(20.dp),
                  border = BorderStroke(1.dp, c.accent),
                  contentPadding = PaddingValues(horizontal = 14.dp),
                ) { Text("Set up", fontSize = 13.sp, color = c.accent) }
                else -> Pill("Off", c.free, c.ink2)
              }
            }
          }
        }
      }
      SurfaceCard {
        Eyebrow("Memory")
        Text(
          vaultUri?.let { uri ->
            "Lists, notes, facts and the daily diary are kept in your Obsidian vault (${viewModel.vaultLabel(uri)}). " +
              "Without a vault they'd go in ${viewModel.memoryFolderPath}."
          } ?: (
            "Lists, notes, facts and the daily diary are plain text files on this phone, one diary file per day, in " +
              "${viewModel.memoryFolderPath}. To keep them in your Obsidian vault instead, choose it in Settings."
            ),
          fontSize = 13.sp,
          lineHeight = 18.sp,
          color = c.ink2,
        )
      }
      MemorySection(viewModel)
      ToolsSection(viewModel)
      PhoneSettingsSection(viewModel)
      ActionLogSection(viewModel)
    }
  }
}
