package app.lexico.mock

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import app.lexico.ui.common.NameFlag
import app.lexico.ui.common.PersonAvatar

@Composable
fun WideGameCard(g: MockGame, onClick: () -> Unit) {
  GameShell(g, Modifier.fillMaxWidth(), onClick) {
    Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
      RivalAvatar(g, 44.dp)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        NameFlag(g.rival, g.country)
        GameChips(g)
      }
      Score(g.mine, g.theirs, 20)
    }
  }
}

@Composable
fun SmallGameCard(g: MockGame, onClick: () -> Unit) {
  GameShell(g, Modifier.width(150.dp), onClick) {
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        RivalAvatar(g, 32.dp)
        NameFlag(g.rival, g.country)
      }
      Score(g.mine, g.theirs, 18)
      TurnChip(g)
      Origin(g)
    }
  }
}

@Composable
private fun GameShell(g: MockGame, modifier: Modifier, onClick: () -> Unit, content: @Composable () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  Box(
    modifier.alpha(if (g.myTurn) 1f else 0.85f).clip(shape).background(if (g.myTurn) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (g.myTurn) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick),
  ) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GameChips(g: MockGame) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    TurnChip(g)
    Origin(g)
  }
}

@Composable
fun RivalAvatar(g: MockGame, size: androidx.compose.ui.unit.Dp) {
  val bot = g.bot ?: return PersonAvatar(g.rival, g.country, size = size)
  androidx.compose.foundation.Image(
    androidx.compose.ui.res.painterResource(bot), null,
    Modifier.size(size).clip(androidx.compose.foundation.shape.CircleShape),
    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
  )
}

@Composable
private fun Origin(g: MockGame) {
  val text = when {
    g.bot != null -> "🤖 Contra bot"
    g.tournament != null -> "🏆 ${g.tournament.name} · ${g.leg}"
    g.clocks != null -> "⏱ Con tiempo"
    else -> "✉ Correspondencia"
  }
  Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}

@Composable
private fun TurnChip(g: MockGame) {
  val colors = MaterialTheme.colorScheme
  g.clocks?.let { (mine, _) -> return Chip("En vivo · ⏱ $mine", Color(0xFF2E9E5B), Color.White) }
  if (g.bot != null) return Chip("Tu turno", colors.primary, colors.onPrimary)
  when {
    g.urgent -> Chip("Tu turno · ${g.left}", Color(0xFFB3261E), Color.White)
    g.myTurn -> Chip("Tu turno · ${g.left}", colors.primary, colors.onPrimary)
    else -> Chip("Su turno · ${g.left}", colors.surface, colors.onSurfaceVariant)
  }
}

@Composable
fun Chip(text: String, background: Color, content: Color) {
  Text(
    text, Modifier.background(background, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 2.dp),
    fontSize = 12.sp, fontWeight = FontWeight.Bold, color = content, maxLines = 1,
  )
}

@Composable
private fun Score(mine: Int, rival: Int, size: Int) {
  val lead = MaterialTheme.colorScheme.primary
  Text(
    buildAnnotatedString {
      withStyle(SpanStyle(color = lead)) { append("$mine") }
      withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) { append(" – ") }
      append("$rival")
    },
    fontSize = size.sp, fontWeight = FontWeight.Black, maxLines = 1,
  )
}
