package app.lexico.ui.classic

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.lexico.ui.board.TilePlacer
import kotlinx.coroutines.delay

private const val WINDOW_MS = 20_000L
private const val TICK_MS = 200L
private val RING = 64.dp
private val RING_STROKE = 6.dp
private val BUTTON_PADDING = PaddingValues(horizontal = 8.dp)

@Composable
internal fun BagOutShown(view: ClassicView, c: TilePlacer, actions: ClassicActions) {
  val deadline = view.finalDeadline?.takeIf { view.finalPass && !view.watching && view.end == null } ?: return
  var answered by remember(deadline, view.moves.size) { mutableStateOf(false) }
  val left = millisLeft(deadline)
  if (answered || left <= 0 || left > WINDOW_MS) return
  BagOutDialog(view.opponent, lastWords(view), left, onClaim = { answered = true; c.recall(); actions.claim() }) {
    answered = true
    c.recall()
    actions.pass()
  }
}

@Composable
private fun millisLeft(deadline: Long): Long {
  var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
  LaunchedEffect(deadline) {
    while (true) {
      now = SystemClock.elapsedRealtime()
      delay(TICK_MS)
    }
  }
  return deadline - now
}

private fun lastWords(view: ClassicView): List<String> {
  val last = view.moves.lastOrNull() ?: return emptyList()
  return last.words.ifEmpty { listOf(last.text).filter { it.isNotEmpty() } }
}

@Composable
private fun BagOutDialog(rival: String, words: List<String>, left: Long, onClaim: () -> Unit, onAccept: () -> Unit) {
  Dialog(onDismissRequest = {}, properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
      Column(
        Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        CountdownRing(left)
        Text("$rival se pegó", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Text("La última jugada consistió en:", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        WordChips(words)
        BagOutButtons(onClaim, onAccept)
      }
    }
  }
}

@Composable
private fun CountdownRing(left: Long) {
  val track = MaterialTheme.colorScheme.surfaceVariant
  val fill = MaterialTheme.colorScheme.primary
  Box(Modifier.size(RING), contentAlignment = Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) { ring(track, 360f); ring(fill, 360f * left / WINDOW_MS) }
    Text(((left + 999) / 1000).toString(), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
  }
}

private fun DrawScope.ring(color: Color, sweep: Float) {
  val stroke = RING_STROKE.toPx()
  val inset = stroke / 2
  drawArc(color, -90f, sweep, false, Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordChips(words: List<String>) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    words.forEach { WordChip(it) }
  }
}

@Composable
private fun WordChip(word: String) {
  Text(
    word, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
    modifier = Modifier.background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(50)).padding(horizontal = 14.dp, vertical = 6.dp),
  )
}

@Composable
private fun BagOutButtons(onClaim: () -> Unit, onAccept: () -> Unit) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    OutlinedButton(onClaim, Modifier.weight(1f), contentPadding = BUTTON_PADDING) { Text("Reclamar jugada", maxLines = 1, softWrap = false) }
    Button(onAccept, Modifier.weight(1f), contentPadding = BUTTON_PADDING) { Text("Aceptar jugada", maxLines = 1, softWrap = false) }
  }
}
