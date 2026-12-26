package app.lexico.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class TourItem(
  val id: String, val name: String, val test: Boolean, val state: String, val players: Int, val joined: Boolean,
  val champion: String = "", val leader: String = "", val myPlace: Int = 0, val myPoints: Double = 0.0, val myLeft: Int = 0,
  val closesAt: Long = 0, val endsAt: Long = 0, val endedAt: Long = 0,
) {
  val open: Boolean get() = state == "open"
  val ended: Boolean get() = state == "ended"
  val myPlayed: Int get() = 2 * (players - 1) - myLeft
}

val TOUR_GOLD = Color(0xFFFFC85A)

const val TOUR_MAX = 8

const val TOUR_LIMIT = 2

fun atTourLimit(tours: List<TourItem>): Boolean = tours.count { it.joined && !it.test && !it.ended } >= TOUR_LIMIT

fun pointsText(points: Double): String {
  val whole = points.toInt()
  val half = points - whole >= 0.5
  return when {
    whole == 0 && half -> "½"
    half -> "$whole½"
    else -> "$whole"
  }
}

fun tourKind(t: TourItem): String = when {
  t.test -> "Prueba"
  t.ended -> "Terminado"
  t.open && t.joined && t.players < 4 -> "Inscrito"
  t.open && t.players < 4 -> "Inscripción abierta"
  else -> "Jugando"
}

fun tourDetail(t: TourItem): String = when {
  t.ended && t.champion.isNotEmpty() -> "Campeón: ${t.champion}"
  t.ended -> "Terminado"
  t.joined && t.myPlace > 0 && t.players >= 4 && t.myPlayed == 0 -> "${t.myLeft} por jugar"
  t.joined && t.myPlace > 0 && t.players >= 4 -> "Vas ${t.myPlace}.º · ${pointsText(t.myPoints)} pts · ${t.myLeft} por jugar"
  t.open -> "${t.players}/$TOUR_MAX jugadores"
  t.leader.isNotEmpty() -> "Líder: ${t.leader}"
  else -> "${t.players} jugadores"
}

private fun tourShort(t: TourItem): String = when {
  t.ended && t.champion.isNotEmpty() -> "🏆 ${t.champion}"
  t.joined && t.myPlace > 0 && t.players >= 4 && t.myPlayed == 0 -> "${t.myLeft} por jugar"
  t.joined && t.myPlace > 0 && t.players >= 4 -> "${t.myPlace}.º · ${pointsText(t.myPoints)} pts"
  t.open && t.joined -> "Inscrito · ${t.players}/$TOUR_MAX"
  t.open && !t.test -> "${t.players}/$TOUR_MAX · Inscribirme ›"
  t.test -> "Prueba · ${t.players} jugadores"
  else -> "${t.players} jugadores"
}

private fun highlighted(t: TourItem): Boolean = t.open && !t.joined && !t.test

@Composable
fun CompactTournamentRow(tours: List<TourItem>, open: (String) -> Unit) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(tours) { CompactTournament(it) { open(it.id) } } }
}

@Composable
private fun CompactTournament(t: TourItem, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(14.dp)
  val lit = highlighted(t)
  Row(
    Modifier.clip(shape).background(if (lit) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (lit) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(22.dp), tint = TOUR_GOLD)
    Column {
      Text(t.name, fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1)
      Text(tourShort(t), style = MaterialTheme.typography.labelMedium, color = if (lit) colors.primary else colors.onSurfaceVariant, maxLines = 1)
    }
  }
}

@Composable
fun WideTournamentCard(t: TourItem, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  val lit = highlighted(t)
  Row(
    Modifier.fillMaxWidth().clip(shape).background(if (lit) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (lit) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick).padding(14.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(34.dp), tint = TOUR_GOLD)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(tourKind(t), style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
      Text(t.name, fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 22.sp, maxLines = 1)
      Text(tourDetail(t), style = MaterialTheme.typography.bodySmall)
    }
    Text(if (lit) "Inscribirme ›" else "Ver tabla ›", style = MaterialTheme.typography.labelLarge, color = colors.primary)
  }
}

@Composable
fun HomeTournamentCard(t: TourItem, open: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(18.dp)
  Row(
    Modifier.fillMaxWidth().clip(shape).background(colors.surfaceVariant, shape).border(BorderStroke(1.dp, colors.outlineVariant), shape)
      .clickable(onClick = open).padding(horizontal = 16.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(38.dp), tint = colors.primary)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text("Torneo ${t.name}", fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 19.sp, lineHeight = 23.sp, maxLines = 2)
      Text("${t.players} de $TOUR_MAX inscritos", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
    }
    JoinState(t, open)
  }
}

@Composable
private fun JoinState(t: TourItem, open: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  when {
    t.joined -> Text("Inscrito ✓", style = MaterialTheme.typography.labelLarge, color = colors.primary)
    t.test -> Text("Prueba", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
    else -> Button(onClick = open, contentPadding = PaddingValues(horizontal = 14.dp)) { Text("Inscribirme", maxLines = 1) }
  }
}
