package app.lexico.mock

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import app.lexico.ui.common.Header
import app.lexico.ui.common.NameFlag
import app.lexico.ui.common.PersonAvatar

@Composable
fun TournamentsSection(pending: (String) -> Unit) = Section("Torneos") {
  Scroll { TOURS.forEach { WideTournamentCard(it) { pending(it.name) } } }
}

@Composable
fun GamesSection(pending: (String) -> Unit) = Section("Partidas") {
  val ongoing = GAMES + BOT_GAMES
  var tab by remember { mutableIntStateOf(if (ongoing.isEmpty()) 1 else 0) }
  PrimaryTabRow(selectedTabIndex = tab) {
    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("En curso (${ongoing.size})") })
    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Históricas") })
  }
  Scroll {
    if (tab == 0) ongoing.forEach { WideGameCard(it) { pending(it.rival) } }
    else FINISHED.forEach { FinishedRow(it) { pending("Repasar") } }
  }
}

@Composable
fun MinigamesSection(pending: (String) -> Unit) = Section("Minijuegos") {
  Scroll {
    MINIGAMES.chunked(2).forEach { pair ->
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        pair.forEach { MinigameSquare(it, Modifier.weight(1f)) { pending(it.name) } }
        if (pair.size == 1) Box(Modifier.weight(1f))
      }
    }
  }
}

@Composable
fun PeopleSection(pending: (String) -> Unit) = Section("Personas") {
  var query by remember { mutableStateOf("") }
  OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), placeholder = { Text("Buscar jugador") }, singleLine = true)
  Scroll {
    RANKING.withIndex().filter { it.value.name.contains(query, ignoreCase = true) }.forEach { (i, r) -> RankRow(i + 1, r) { pending(r.name) } }
  }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Header(title, null)
    content()
  }
}

@Composable
private fun Scroll(content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun FinishedRow(f: Finished, onClick: () -> Unit) {
  Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
      FinishedAvatar(f)
      Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        NameFlag(f.rival, f.country)
        Text("${f.origin} · ${f.day}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = MaterialTheme.colorScheme.primary)) { append("${f.mine}") }
            append(" – ${f.theirs}")
          },
          fontWeight = FontWeight.Black, fontSize = 18.sp,
        )
        Text(if (f.won) "Ganaste" else "Perdiste", style = MaterialTheme.typography.labelMedium, color = if (f.won) WIN else LOSS)
      }
    }
  }
}

@Composable
private fun FinishedAvatar(f: Finished) {
  val bot = f.bot ?: return PersonAvatar(f.rival, f.country, size = 40.dp)
  Image(painterResource(bot), null, Modifier.size(40.dp).clip(CircleShape), contentScale = ContentScale.Crop)
}

@Composable
private fun MinigameSquare(m: Minigame, modifier: Modifier, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(20.dp)
  Column(
    modifier.aspectRatio(1f).clip(shape).background(colors.surfaceVariant, shape)
      .border(BorderStroke(1.dp, colors.outlineVariant), shape).clickable(onClick = onClick).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    BigTile(m.letter, m.value)
    Text(m.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
  }
}

@Composable
private fun BigTile(letter: String, value: Int) {
  Box(Modifier.size(64.dp).background(TILE, RoundedCornerShape(12.dp))) {
    Text(letter, Modifier.align(Alignment.Center), fontSize = 36.sp, fontWeight = FontWeight.Black, color = INK)
    Text("$value", Modifier.align(Alignment.BottomEnd).padding(end = 6.dp, bottom = 2.dp), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = INK)
  }
}

@Composable
private fun RankRow(place: Int, r: Ranked, onClick: () -> Unit) {
  val me = r.name == "Davier"
  val colors = MaterialTheme.colorScheme
  Surface(onClick = onClick, color = if (me) colors.primaryContainer else colors.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
      Text("$place", Modifier.width(28.dp), fontWeight = FontWeight.Black, fontSize = 18.sp, color = medal(place) ?: colors.onSurfaceVariant)
      PersonAvatar(r.name, r.country)
      NameFlag(r.name, r.country, Modifier.weight(1f))
      Column(horizontalAlignment = Alignment.End) {
        Text("${r.wins}", fontWeight = FontWeight.Black, fontSize = 18.sp)
        Text("de ${r.played}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
      }
    }
  }
}

private fun medal(place: Int): Color? = when (place) {
  1 -> Color(0xFFFFC85A)
  2 -> Color(0xFFD9D9D9)
  3 -> Color(0xFFD08A4E)
  else -> null
}

private val WIN = Color(0xFF9FE3B0)

private val LOSS = Color(0xFFFF8A80)

private val TILE = Color(0xFFF5E6CC)

private val INK = Color(0xFF2A140C)
