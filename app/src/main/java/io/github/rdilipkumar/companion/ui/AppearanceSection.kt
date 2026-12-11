package io.github.rdilipkumar.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.rdilipkumar.companion.settings.AppSettings

/** Settings › Appearance, from the Voice Companion design canvas: theme cards, text size, and follow the phone. */
@Composable
internal fun AppearanceSection(settings: AppSettings) {
  val themeId by settings.themeId.collectAsStateWithLifecycle()
  val textSizeId by settings.textSizeId.collectAsStateWithLifecycle()
  val choice = ThemeChoice.byId(themeId)
  val textSize = TextSizeChoice.byId(textSizeId)
  val phoneDark = isSystemInDarkTheme()
  val showing = choice.look(phoneDark)

  SectionTitle("Appearance", "Pick a theme and a text size. Midnight, Paper, Terminal and Clear bring their own fonts.")
  Card(Modifier.fillMaxWidth()) {
    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      Column(
        Modifier.fillMaxWidth().clip(MaterialTheme.shapes.small).background(harness.free).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text("Preview", fontSize = 12.sp, color = harness.ink2)
        Text("Done. Your focus playlist is playing.", style = MaterialTheme.typography.titleMedium, color = harness.ink)
      }

      Eyebrow("Theme")
      ThemeChoice.cards.chunked(2).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          row.forEach { card ->
            val look = card.look(phoneDark)
            ThemeCard(look, selected = look.name == showing.name, modifier = Modifier.weight(1f)) {
              settings.setThemeId(card.id)
            }
          }
        }
      }

      Eyebrow("Text size")
      Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        TextSizeChoice.entries.forEach { size ->
          val on = size == textSize
          val shape = MaterialTheme.shapes.small
          Box(
            Modifier.weight(1f).height(44.dp).clip(shape).background(harness.surface)
              .border(2.dp, if (on) harness.accent else harness.line, shape)
              .selectable(selected = on, role = Role.RadioButton) { settings.setTextSizeId(size.id) },
            contentAlignment = Alignment.Center,
          ) {
            Text(size.label, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = harness.ink)
          }
        }
      }

      Row(
        Modifier.fillMaxWidth()
          .toggleable(value = choice.followsPhone, role = Role.Switch) { on ->
            settings.setThemeId(choice.withFollowPhone(on, phoneDark).id)
          }
          .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text("Match phone's light / dark", fontSize = 15.sp, fontWeight = FontWeight.Medium, color = harness.ink)
          Text(
            if (choice.isClassic) {
              "When on, Classic light is used when the phone is light and Classic dark when it's dark. Picking a theme above turns this off."
            } else {
              "When on, Paper is used when the phone is light and Midnight when it's dark. Picking a theme above turns this off."
            },
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = harness.ink2,
          )
        }
        Switch(checked = choice.followsPhone, onCheckedChange = null)
      }
    }
  }
}

/** A small card drawn in the theme's own colours and fonts, so you can see it before picking it. */
@Composable
private fun ThemeCard(look: HarnessLook, selected: Boolean, modifier: Modifier = Modifier, onPick: () -> Unit) {
  val c = look.colors
  val shape = RoundedCornerShape(14.dp)
  Column(
    modifier.clip(shape).background(c.bg)
      .border(2.dp, if (selected) harness.accent else harness.line, shape)
      .selectable(selected = selected, role = Role.RadioButton, onClick = onPick)
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
      Box(Modifier.size(14.dp).clip(CircleShape).background(c.accent))
      Box(Modifier.size(14.dp).clip(CircleShape).background(c.heavy))
    }
    Text(look.name, fontFamily = look.heading, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = c.ink, maxLines = 2)
    Text(
      look.fontNames,
      fontFamily = look.body,
      fontSize = 11.sp,
      lineHeight = 14.sp,
      color = c.ink2,
      maxLines = 2,
      overflow = TextOverflow.Ellipsis,
    )
  }
}
