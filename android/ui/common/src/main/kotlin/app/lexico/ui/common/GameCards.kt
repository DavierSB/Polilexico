package app.lexico.ui.common

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

data class OngoingGame(
  val id: String, val rival: String, val country: String, val mine: Int, val theirs: Int, val myTurn: Boolean, val origin: String,
  val dueAt: Long = 0, val warned: Boolean = false, val live: LiveItem? = null, val result: String = "", val paused: Boolean = false,
  val face: (@Composable (Dp) -> Unit)? = null, val scored: Boolean = true,
)

private val URGENT_RED = Color(0xFFB3261E)
private val LIVE_GREEN = Color(0xFF2E9E5B)
private const val URGENT_WINDOW_MS = 2 * 3_600_000L

fun ongoingOf(a: AdjournedItem): OngoingGame = OngoingGame(
  a.id, a.opponent, a.country, a.turn.myScore, a.turn.rivalScore, a.turn.myTurn && a.pending, originOf(a),
  a.turn.dueAt, a.turn.warned, result = a.result, paused = a.duplicate || !a.untimed, scored = !a.duplicate,
)

fun ongoingOf(l: LiveItem): OngoingGame =
  OngoingGame(l.id, l.opponent, l.country, l.myScore, l.rivalScore, l.myTurn && l.result.isEmpty(), "⏱ Con tiempo", live = l, result = l.result)

private fun originOf(a: AdjournedItem): String = when {
  a.tourName.isNotEmpty() -> "🏆 ${a.tourName} · ${if (a.leg == 2) "vuelta" else "ida"}"
  a.duplicate -> "Duplicada"
  a.untimed -> "✉ Correspondencia"
  else -> "⏱ Con tiempo"
}

fun ongoingOrder(games: List<OngoingGame>): List<OngoingGame> =
  games.sortedWith(compareBy({ it.live == null }, { it.result.isNotEmpty() }, { !it.myTurn }, { it.paused }, { it.dueAt }))

@Composable
fun WideGameCard(g: OngoingGame, onClick: () -> Unit) {
  GameShell(g, Modifier.fillMaxWidth(), onClick) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
      RivalFace(g, 44.dp)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        NameFlag(g.rival, g.country)
        GameChips(g)
      }
      if (g.scored) MyScore(g.mine, g.theirs, 20)
    }
  }
}

@Composable
fun SmallGameCard(g: OngoingGame, onClick: () -> Unit) {
  GameShell(g, Modifier.width(150.dp), onClick) {
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RivalFace(g, 32.dp)
        NameFlag(g.rival, g.country)
      }
      if (g.scored) MyScore(g.mine, g.theirs, 18)
      TurnChip(g)
      Origin(g)
    }
  }
}

@Composable
private fun GameShell(g: OngoingGame, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  val lit = g.myTurn || g.result.isNotEmpty()
  Box(
    modifier.alpha(if (lit) 1f else 0.85f).clip(shape).background(if (lit) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (lit) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick),
  ) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameChips(g: OngoingGame) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    TurnChip(g)
    Origin(g)
  }
}

@Composable
private fun RivalFace(g: OngoingGame, size: Dp) {
  g.face?.let { return it(size) }
  PersonAvatar(g.rival, g.country, size = size)
}

@Composable
private fun Origin(g: OngoingGame) {
  Text(g.origin, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

@Composable
private fun TurnChip(g: OngoingGame) {
  val colors = MaterialTheme.colorScheme
  when {
    g.result.isNotEmpty() -> CorrChip(resultText(g.result), colors.primary, colors.onPrimary)
    g.live != null -> LiveClock(g.live)
    g.face != null -> CorrChip("Tu turno", colors.primary, colors.onPrimary)
    g.paused -> CorrChip("Aplazada", colors.surface, colors.onSurfaceVariant)
    else -> DeadlineChip(g)
  }
}

@Composable
private fun DeadlineChip(g: OngoingGame) {
  val colors = MaterialTheme.colorScheme
  val now by produceState(System.currentTimeMillis()) { while (true) { delay(60_000L); value = System.currentTimeMillis() } }
  val left = timeLeft(g.dueAt, now)
  when {
    g.myTurn && (g.warned || g.dueAt - now < URGENT_WINDOW_MS) -> CorrChip("Tu turno · $left", URGENT_RED, Color.White)
    g.myTurn -> CorrChip("Tu turno · $left", colors.primary, colors.onPrimary)
    else -> CorrChip("Su turno · $left", colors.surface, colors.onSurfaceVariant)
  }
}

@Composable
private fun LiveClock(l: LiveItem) {
  val now by produceState(SystemClock.elapsedRealtime()) { while (true) { delay(1_000L); value = SystemClock.elapsedRealtime() } }
  val left = ((if (l.myTurn) l.myMs else l.rivalMs) - (now - l.at)).coerceAtLeast(0) / 1_000
  CorrChip("En vivo · ⏱ ${left / 60}:${(left % 60).toString().padStart(2, '0')}", LIVE_GREEN, Color.White)
}

private fun resultText(result: String): String = when (result) { "win" -> "Ganaste"; "loss" -> "Perdiste"; else -> "Empate" }

@Composable
fun MyScore(mine: Int, rival: Int, size: Int) {
  Text(
    buildAnnotatedString {
      withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("$mine") }
      withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" – ") }
      append("$rival")
    },
    fontSize = size.sp, fontWeight = FontWeight.Black, maxLines = 1,
  )
}
