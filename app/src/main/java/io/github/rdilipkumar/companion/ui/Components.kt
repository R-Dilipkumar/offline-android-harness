package io.github.rdilipkumar.companion.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Line icons in the design canvas's style: 24 px grid, 2 px round strokes. */
private fun strokeIcon(name: String, vararg paths: String): ImageVector {
  val builder = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f)
  for (d in paths) {
    builder.addPath(
      pathData = PathParser().parsePathString(d).toNodes(),
      stroke = SolidColor(Color.Black),
      strokeLineWidth = 2f,
      strokeLineCap = StrokeCap.Round,
      strokeLineJoin = StrokeJoin.Round,
    )
  }
  return builder.build()
}

object HarnessIcons {
  val Chat = strokeIcon("chat", "M4 5h16v11H9l-5 4z")
  val Models = strokeIcon("models", "M7 7h10v10H7z", "M10 3v4", "M14 3v4", "M10 17v4", "M14 17v4", "M3 10h4", "M3 14h4", "M17 10h4", "M17 14h4")
  val Tools = strokeIcon("tools", "M12 3l7 3v5c0 4.5-3 8.5-7 10-4-1.5-7-5.5-7-10V6z", "M9 12l2 2 4-4")
  val Settings = strokeIcon("settings", "M4 7h10", "M18 7h2", "M4 17h4", "M12 17h8", "M16 5v4", "M10 15v4")
  val Send = strokeIcon("send", "M5 12h13", "M13 6l6 6-6 6")
  val Stop = strokeIcon("stop", "M7 7h10v10H7z")
  val Mic = strokeIcon("mic", "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0z", "M5 11a7 7 0 0 0 14 0", "M12 18v3")
  val MicOff = strokeIcon("mic-off", "M9 6a3 3 0 0 1 6 0v5a3 3 0 0 1-6 0z", "M5 11a7 7 0 0 0 14 0", "M12 18v3", "M4 4l16 16")
  val Tool = strokeIcon("tool", "M14.5 4.5a4 4 0 0 0 5 5L12 17l-3-3z", "M9 14l-5 5", "M7 19l-2-2")
  val Plus = strokeIcon("plus", "M12 5v14", "M5 12h14")
  val Chevron = strokeIcon("chevron", "M9 6l6 6-6 6")
  val Log = strokeIcon("log", "M6 4h12v16H6z", "M9 8h6", "M9 12h6", "M9 16h4")
}

private val tileShape = RoundedCornerShape(10.dp)

/** A white (or dark) panel with rounded corners: the design's card. */
@Composable
fun SurfaceCard(modifier: Modifier = Modifier, padded: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
  Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(harness.surface).then(if (padded) Modifier.padding(16.dp) else Modifier),
    verticalArrangement = if (padded) Arrangement.spacedBy(12.dp) else Arrangement.Top,
    content = content,
  )
}

/** The screen's title row, with room for pills or buttons on the right. */
@Composable
fun ScreenHeader(
  title: String,
  modifier: Modifier = Modifier,
  onBack: (() -> Unit)? = null,
  trailing: @Composable RowScope.() -> Unit = {},
) {
  Row(
    modifier.fillMaxWidth().padding(start = if (onBack == null) 16.dp else 4.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    onBack?.let { TextButton(onClick = it) { Text("‹ Back", color = harness.accent) } }
    Text(
      title,
      modifier = Modifier.weight(1f),
      fontSize = 22.sp,
      fontWeight = FontWeight.SemiBold,
      fontFamily = MaterialTheme.typography.titleLarge.fontFamily,
      letterSpacing = (-0.01).em,
      color = harness.ink,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
    )
    trailing()
  }
}

/** A small rounded status label, optionally with a dot, like "Shizuku on". */
@Composable
fun Pill(text: String, bg: Color, fg: Color, dot: Boolean = false) {
  Row(
    Modifier.height(28.dp).clip(RoundedCornerShape(14.dp)).background(bg).padding(horizontal = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (dot) Box(Modifier.size(8.dp).clip(CircleShape).background(fg))
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = fg, maxLines = 1)
  }
}

/** The small uppercase label above a big number or a group. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
  Text(
    text.uppercase(),
    modifier = modifier,
    fontSize = 11.sp,
    fontWeight = FontWeight.SemiBold,
    letterSpacing = 0.08.em,
    color = harness.ink2,
  )
}

/** A card's own heading row, with a short note on the right. */
@Composable
fun CardTitle(title: String, aside: String = "", modifier: Modifier = Modifier) {
  Row(
    modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp),
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Text(title, Modifier.weight(1f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, fontFamily = MaterialTheme.typography.titleSmall.fontFamily, color = harness.ink)
    if (aside.isNotEmpty()) Text(aside, fontSize = 12.sp, color = harness.ink2)
  }
}

/** A rounded square with a letter or an icon, in front of a list row. */
@Composable
fun Tile(letter: String? = null, icon: ImageVector? = null, bg: Color = harness.accentSoft, fg: Color = harness.accent) {
  Box(Modifier.size(36.dp).clip(tileShape).background(bg), contentAlignment = Alignment.Center) {
    when {
      icon != null -> Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
      letter != null -> Text(letter.take(1).uppercase(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = fg)
    }
  }
}

/** One row of a list inside a card: a line above, a tile, the words, and anything on the right. */
@Composable
fun ListRow(
  title: String,
  modifier: Modifier = Modifier,
  subtitle: String? = null,
  leading: (@Composable () -> Unit)? = null,
  divider: Boolean = true,
  trailing: @Composable RowScope.() -> Unit = {},
) {
  Column(modifier.fillMaxWidth()) {
    if (divider) HorizontalDivider(color = harness.line)
    Row(
      Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      leading?.invoke()
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = harness.ink)
        if (!subtitle.isNullOrEmpty()) Text(subtitle, fontSize = 12.sp, lineHeight = 1.4.em, color = harness.ink2)
      }
      trailing()
    }
  }
}

/** A thin rounded bar for loading and reading progress; null [progress] means "busy, length unknown". */
@Composable
fun ProgressLine(progress: Float?, modifier: Modifier = Modifier, color: Color = harness.accent) {
  if (progress == null) {
    androidx.compose.material3.LinearProgressIndicator(
      modifier = modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
      color = color,
      trackColor = harness.free,
    )
  } else {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)).background(harness.free)) {
      Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(4.dp)).background(color))
    }
  }
}
