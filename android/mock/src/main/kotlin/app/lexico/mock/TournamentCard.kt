package app.lexico.mock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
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
import app.lexico.ui.common.Mulish

data class TourCard(val kind: String, val name: String, val detail: String, val action: String, val open: Boolean, val short: String = "")

val TOURS = listOf(
  TourCard("Jugando", "Hiñendo", "Vas 2.º · 7 pts · 3 te toca", "Ver tabla", open = false, short = "2.º · 3 te toca"),
  TourCard("Jugando", "Aroideas", "Vas 5.º · 2 pts", "Ver tabla", open = false, short = "5.º · 2 pts"),
  TourCard("Inscripción abierta", "Saetando", "5/8 jugadores · cierra jue", "Inscribirme", open = true, short = "5/8 · Inscribirme ›"),
)

@Composable
fun TournamentRow(pending: (String) -> Unit) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(TOURS) { TournamentTile(it) { pending(it.name) } } }
}

@Composable
private fun TournamentTile(t: TourCard, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  Column(
    Modifier.width(180.dp).clip(shape).background(if (t.open) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (t.open) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(18.dp), tint = GOLD)
      Text(t.kind, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
    }
    Text(t.name, fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 20.sp, maxLines = 1)
    Text(t.detail, style = MaterialTheme.typography.bodySmall, maxLines = 1)
    Text("${t.action} ›", style = MaterialTheme.typography.labelLarge, color = colors.primary)
  }
}

private val GOLD = Color(0xFFFFC85A)

@Composable
fun WideTournamentCard(t: TourCard, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(16.dp)
  Row(
    Modifier.fillMaxWidth().clip(shape).background(if (t.open) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (t.open) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick).padding(14.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(34.dp), tint = GOLD)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(t.kind, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
      Text(t.name, fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 22.sp)
      Text(t.detail, style = MaterialTheme.typography.bodySmall)
    }
    Text("${t.action} ›", style = MaterialTheme.typography.labelLarge, color = colors.primary)
  }
}

@Composable
fun CompactTournamentRow(pending: (String) -> Unit) {
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(TOURS) { CompactTournament(it) { pending(it.name) } } }
}

@Composable
private fun CompactTournament(t: TourCard, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(14.dp)
  Row(
    Modifier.clip(shape).background(if (t.open) colors.primaryContainer else colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, if (t.open) colors.primary else colors.outlineVariant), shape).clickable(onClick = onClick)
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Icon(painterResource(R.drawable.ic_trophy), null, Modifier.size(22.dp), tint = GOLD)
    Column {
      Text(t.name, fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 1)
      Text(t.short, style = MaterialTheme.typography.labelMedium, color = if (t.open) colors.primary else colors.onSurfaceVariant, maxLines = 1)
    }
  }
}
