package app.lexico.ui.common

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val SECOND_MS = 1_000L
private const val LOW_MS = 60_000L
private val LOW = Color(0xFFB3261E)

data class LiveItem(
  val id: String, val opponent: String, val country: String, val myTurn: Boolean, val myMs: Long, val rivalMs: Long,
  val myScore: Int, val rivalScore: Int, val result: String = "", val at: Long = 0,
)

@Composable
internal fun LiveList(games: List<LiveItem>, open: (String) -> Unit) {
  if (games.isEmpty()) return
  val now by produceState(SystemClock.elapsedRealtime()) { while (true) { delay(SECOND_MS); value = SystemClock.elapsedRealtime() } }
  games.sortedWith(compareBy({ it.result.isNotEmpty() }, { !it.myTurn }, { it.myMs })).forEach { LiveCard(it, now) { open(it.id) } }
}

@Composable
private fun LiveCard(g: LiveItem, now: Long, onClick: () -> Unit) {
  TurnCard(g.myTurn || g.result.isNotEmpty(), onClick) {
    PersonAvatar(g.opponent, g.country, size = 44.dp)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      NameFlag(g.opponent, g.country)
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { LiveChip(g, now) }
    }
    CorrScore(g.myScore, g.rivalScore)
  }
}

@Composable
private fun LiveChip(g: LiveItem, now: Long) {
  val colors = MaterialTheme.colorScheme
  if (g.result.isNotEmpty()) return CorrChip(resultLabel(g.result), colors.primary, colors.onPrimary)
  val left = (if (g.myTurn) g.myMs else g.rivalMs) - (now - g.at)
  when {
    g.myTurn && left < LOW_MS -> CorrChip("Tu turno · ${clockText(left)}", LOW, Color.White)
    g.myTurn -> CorrChip("Tu turno · ${clockText(left)}", colors.primary, colors.onPrimary)
    else -> CorrChip("Su turno · ${clockText(left)}", colors.surface, colors.onSurfaceVariant)
  }
}

private fun resultLabel(result: String): String = when (result) { "win" -> "Ganaste"; "loss" -> "Perdiste"; else -> "Empate" }

private fun clockText(ms: Long): String {
  val seconds = abs(ms) / SECOND_MS
  val text = "${seconds / 60}:${(seconds % 60).toString().padStart(2, '0')}"
  return if (ms < 0) "-$text" else text
}
