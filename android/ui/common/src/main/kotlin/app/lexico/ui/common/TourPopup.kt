package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class TourPopupItem(val key: String, val title: String, val text: String, val enroll: Boolean)

@Composable
fun TourPopup(item: TourPopupItem, enroll: () -> Unit, close: () -> Unit) {
  Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = SCRIM)).clickable(remember { MutableInteractionSource() }, null) {}, Alignment.Center) {
    PopupCard(item, enroll, close)
  }
}

@Composable
private fun PopupCard(item: TourPopupItem, enroll: () -> Unit, close: () -> Unit) {
  var left by remember(item.key) { mutableFloatStateOf(1f) }
  LaunchedEffect(item.key) { countDown(if (item.enroll) ENROLL_MS else INFO_MS) { left = it }; close() }
  Surface(Modifier.width(300.dp), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 16.dp) {
    Column(Modifier.padding(20.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
      Box(Modifier.fillMaxWidth()) {
        TextButton(onClick = close, Modifier.align(Alignment.TopEnd)) { Text("✕", fontSize = 18.sp) }
        Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(64.dp).align(Alignment.Center), tint = TOUR_GOLD)
      }
      Text(item.title, fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 22.sp, textAlign = TextAlign.Center)
      Text(item.text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
      if (item.enroll) Button(onClick = enroll, Modifier.fillMaxWidth()) { Text("Inscribirme") }
      LinearProgressIndicator(progress = { left }, Modifier.fillMaxWidth())
    }
  }
}

private suspend fun countDown(total: Long, tick: (Float) -> Unit) {
  val end = System.currentTimeMillis() + total
  while (System.currentTimeMillis() < end) {
    tick((end - System.currentTimeMillis()).toFloat() / total)
    delay(TICK_MS)
  }
}

private const val ENROLL_MS = 8_000L

private const val INFO_MS = 5_000L

private const val TICK_MS = 50L

private const val SCRIM = 0.45f
