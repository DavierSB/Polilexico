package app.lexico.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private const val HOUR = 3_600_000L
private const val DAY = 24 * HOUR
private const val URGENT_MS = 2 * HOUR
private const val TICK_MS = 60_000L
val DEADLINES = listOf(12 * HOUR, DAY, 2 * DAY, 3 * DAY, 7 * DAY)
const val DEFAULT_DEADLINE = DAY
const val DEADLINE_INFO = "Cada jugada tiene un plazo. Si se agota, pierdes el turno; si se agota dos veces seguidas, pierdes la partida."
private val URGENT = Color(0xFFB3261E)
private val WARN_BG = Color(0xFF5C2A12)
private val WARN_TEXT = Color(0xFFFFB68A)

data class CorrView(
  val deadlineMs: Long = 0, val dueAt: Long = 0, val myTurn: Boolean = false, val myScore: Int = 0, val rivalScore: Int = 0,
  val warned: Boolean = false, val fresh: Boolean = false, val reason: String = "",
)

fun deadlineLabel(ms: Long): String {
  if (ms < DAY) return "${ms / HOUR} h"
  val days = ms / DAY
  return if (days == 1L) "1 día" else "$days días"
}

fun timeLeft(dueAt: Long, now: Long): String {
  val ms = (dueAt - now).coerceAtLeast(0)
  return when {
    ms >= 2 * DAY -> "${ms / DAY} d"
    ms >= 10 * HOUR -> "${ms / HOUR} h"
    ms >= HOUR -> "${ms / HOUR} h ${(ms % HOUR) / 60_000} min"
    else -> "${(ms / 60_000).coerceAtLeast(1)} min"
  }
}

@Composable
internal fun CorrespondenceList(games: List<AdjournedItem>, live: List<LiveItem>, open: (String) -> Unit, openLive: (String) -> Unit) {
  if (games.isEmpty() && live.isEmpty()) return
  val now by produceState(System.currentTimeMillis()) { while (true) { delay(TICK_MS); value = System.currentTimeMillis() } }
  CorrespondenceHead(games.count { it.turn.myTurn } + live.count { it.myTurn })
  LiveList(live, openLive)
  games.sortedBy { it.turn.dueAt }.forEach { CorrCard(it, now) { open(it.id) } }
}

@Composable
private fun CorrespondenceHead(mine: Int) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    Text("En curso", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
    if (mine > 0) Text(
      buildAnnotatedString {
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) { append("$mine") }
        append(" te toca")
      },
      style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
  }
}

@Composable
internal fun TurnCard(mine: Boolean, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  Row(
    Modifier.fillMaxWidth().alpha(if (mine) 1f else 0.78f).clip(shape)
      .background(if (mine) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (mine) colors.primary else colors.outlineVariant), shape)
      .clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, content = content,
  )
}

@Composable
private fun CorrCard(g: AdjournedItem, now: Long, onClick: () -> Unit) {
  TurnCard(g.turn.myTurn, onClick) {
    PersonAvatar(g.opponent, g.country, size = 44.dp)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
      NameFlag(g.opponent, g.country)
      CorrChips(g.turn, now)
    }
    CorrScore(g.turn.myScore, g.turn.rivalScore)
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CorrChips(turn: CorrView, now: Long) {
  val colors = MaterialTheme.colorScheme
  val left = timeLeft(turn.dueAt, now)
  val urgent = turn.myTurn && turn.dueAt - now < URGENT_MS
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    when {
      urgent -> CorrChip("Tu turno · $left", URGENT, Color.White)
      turn.myTurn -> CorrChip("Tu turno · $left", colors.primary, colors.onPrimary)
      else -> CorrChip("Su turno · $left", colors.surface, colors.onSurfaceVariant)
    }
    if (turn.warned) CorrChip("Último aviso", WARN_BG, WARN_TEXT)
    if (turn.fresh) CorrChip("Nueva", colors.surface, colors.onSurfaceVariant)
  }
}

@Composable
internal fun CorrChip(text: String, background: Color, content: Color) {
  Text(
    text, Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp),
    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = content, maxLines = 1,
  )
}

@Composable
internal fun CorrScore(mine: Int, rival: Int) {
  val lead = MaterialTheme.colorScheme.primary
  Text(
    buildAnnotatedString {
      withStyle(SpanStyle(color = lead)) { append("$mine") }
      withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" – ") }
      append("$rival")
    },
    fontSize = 20.sp, fontWeight = FontWeight.Black, maxLines = 1,
  )
}

internal fun verdictLines(g: AdjournedItem): Pair<String, String> {
  val who = "${g.opponent} ${flagOf(g.country)}"
  val score = "Marcador: ${g.turn.myScore} – ${g.turn.rivalScore}."
  val title = when (g.result) { "win" -> "¡Ganaste!"; "loss" -> "Perdiste"; else -> "Empate" }
  val won = g.result == "win"
  return title to when (g.turn.reason) {
    "timeout" -> if (won) "$who no jugó a tiempo dos turnos seguidos. $score" else "No jugaste a tiempo dos turnos seguidos en tu partida con $who. $score"
    "resign" -> if (won) "$who se rindió. $score" else "Te rendiste en tu partida con $who. $score"
    "adjudicated" -> "El torneo terminó y tu partida con $who se adjudicó por puntos. $score"
    else -> "Tu partida con $who terminó. $score"
  }
}
