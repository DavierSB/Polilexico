package app.lexico.ui.common

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties

data class MoveLine(val name: String, val country: String, val text: String)

@Composable
fun MoveBanner(line: MoveLine, count: Int, onPlay: () -> Unit, onClose: () -> Unit, onTimeout: () -> Unit) {
  val progress = remember { Animatable(0f) }
  LaunchedEffect(line) {
    progress.snapTo(0f)
    progress.animateTo(1f, tween(CHAT_BANNER_MS, easing = LinearEasing))
    onTimeout()
  }
  Popup(alignment = Alignment.TopCenter, properties = PopupProperties(focusable = false)) {
    Surface(
      Modifier.statusBarsPadding().padding(horizontal = 8.dp, vertical = 6.dp).widthIn(max = 520.dp).fillMaxWidth(),
      shape = RoundedCornerShape(14.dp), tonalElevation = 6.dp, shadowElevation = 10.dp,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Column {
        MoveRow(line, count, onPlay, onClose)
        LinearProgressIndicator(progress = { 1f - progress.value }, Modifier.fillMaxWidth().padding(horizontal = 20.dp).height(2.dp), drawStopIndicator = {})
      }
    }
  }
}

@Composable
private fun MoveRow(line: MoveLine, count: Int, onPlay: () -> Unit, onClose: () -> Unit) {
  Row(Modifier.padding(start = 10.dp, top = 8.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
    PersonAvatar(line.name, line.country, size = 36.dp)
    Column(Modifier.weight(1f)) {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(line.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (count > 1) CountChip(count)
      }
      Text(line.text, fontStyle = FontStyle.Italic, maxLines = 1, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Button(onClick = onPlay) { Text("Jugar") }
    IconButton(onClick = onClose) { Text("✕", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
  }
}
