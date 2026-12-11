package io.github.rdilipkumar.companion.ui

import io.github.rdilipkumar.companion.agent.tools.Need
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

  fun isMet(need: Need): Boolean = when (need) {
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
    }
  }

  val connectorChoicesNow = connectorChoices
  val cards = viewModel.connectors.all.filter { it.tools.isNotEmpty() }
  val onCards = cards.filter { connectorChoicesNow[it.id] ?: it.onByDefault }
  val ready = onCards.count { card -> card.tools.flatMap { it.spec.needs }.all(::isMet) }
  val c = harness
  Column(modifier.verticalScroll(rememberScrollState())) {
    ScreenHeader("Abilities")
    Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      SurfaceCard {
        Eyebrow("Connectors ready")
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          Text("$ready", fontSize = 40.sp, lineHeight = 44.sp, fontWeight = FontWeight.SemiBold, color = c.ink)
          Text("of ${onCards.size} switched on", Modifier.padding(bottom = 6.dp), fontSize = 14.sp, color = c.ink2)
        }
        ProgressLine(if (onCards.isEmpty()) 0f else ready.toFloat() / onCards.size, color = c.good)
        Text(
          "It checks this each time you open this tab. Each connector below says what it still needs, with a button to " +
            "set it up. Everything here is data you can add, switch, change or remove, except a few built-in tools.",
          fontSize = 13.sp,
          lineHeight = 18.sp,
          color = c.ink2,
        )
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
      ToolsSection(viewModel, ::isMet, ::setUp)
      PhoneSettingsSection(viewModel)
      ActionLogSection(viewModel)
    }
  }
}
