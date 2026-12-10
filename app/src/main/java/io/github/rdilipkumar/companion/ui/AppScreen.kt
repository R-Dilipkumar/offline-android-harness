package io.github.rdilipkumar.companion.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun CompanionTheme(content: @Composable () -> Unit) {
  val context = LocalContext.current
  val colors = if (isSystemInDarkTheme()) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
  MaterialTheme(colorScheme = colors, content = content)
}

@Composable
fun AppScreen(viewModel: CompanionViewModel) {
  var tab by rememberSaveable { mutableIntStateOf(TAB_CHAT) }
  val requestedTab by viewModel.requestedTab.collectAsStateWithLifecycle()
  LaunchedEffect(requestedTab) { requestedTab?.let { tab = it } }
  Scaffold(
    bottomBar = {
      NavigationBar {
        NavigationBarItem(
          selected = tab == TAB_CHAT,
          onClick = { tab = TAB_CHAT },
          icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null) },
          label = { Text("Chat") },
        )
        NavigationBarItem(
          selected = tab == TAB_MODELS,
          onClick = { tab = TAB_MODELS },
          icon = { Icon(Icons.Filled.Memory, contentDescription = null) },
          label = { Text("Models") },
        )
        NavigationBarItem(
          selected = tab == TAB_ABILITIES,
          onClick = { tab = TAB_ABILITIES },
          icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null) },
          label = { Text("Abilities") },
        )
        NavigationBarItem(
          selected = tab == TAB_SETTINGS,
          onClick = { tab = TAB_SETTINGS },
          icon = { Icon(Icons.Filled.Settings, contentDescription = null) },
          label = { Text("Settings") },
        )
      }
    },
  ) { padding ->
    val content = Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()
    when (tab) {
      TAB_CHAT -> ChatScreen(viewModel, content)
      TAB_MODELS -> ModelsScreen(viewModel, content)
      TAB_ABILITIES -> AbilitiesScreen(viewModel, content)
      else -> SettingsScreen(viewModel, content)
    }
  }
}

private const val TAB_CHAT = 0
private const val TAB_MODELS = 1
private const val TAB_SETTINGS = 2
private const val TAB_ABILITIES = 3
