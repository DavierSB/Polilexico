package app.lexico.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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

enum class HomeTab(val title: String, val icon: Int) {
  PEOPLE("Personas", R.drawable.ic_people),
  MINIGAMES("Minijuegos", R.drawable.ic_puzzle),
  TOURNAMENTS("Torneos", R.drawable.ic_trophy),
  GAMES("Partidas", R.drawable.ic_history),
  DICTIONARY("Diccionario", R.drawable.ic_book),
}

data class RankItem(val name: String, val country: String, val games: Int, val wins: Int)

data class HistoryItem(val key: String, val title: String, val detail: String, val score: String, val won: Boolean?)

data class MinigameItem(val name: String, val letter: String, val value: Int, val open: () -> Unit)

@Composable
fun BottomTabs(current: HomeTab?, go: (HomeTab) -> Unit) {
  NavigationBar(Modifier.fillMaxWidth()) {
    HomeTab.entries.forEach { TabItem(it, current, go) }
  }
}

@Composable
private fun RowScope.TabItem(tab: HomeTab, current: HomeTab?, go: (HomeTab) -> Unit) {
  NavigationBarItem(
    selected = tab == current, onClick = { go(tab) },
    icon = { Icon(painterResource(tab.icon), null, Modifier.size(28.dp), tint = MaterialTheme.colorScheme.primary) },
    label = { Text(tab.title, maxLines = 1, softWrap = false, fontSize = 11.sp) },
  )
}

@Composable
fun SectionFrame(tab: HomeTab, back: () -> Unit, go: (HomeTab) -> Unit, extra: @Composable () -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.fillMaxSize()) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Header(tab.title, back, fullChip = true, extra = extra)
      content()
    }
    BottomTabs(tab, go)
  }
}

@Composable
private fun ColumnScope.Scroll(content: @Composable ColumnScope.() -> Unit) {
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

class ProfileAction(val label: String, val go: () -> Unit)

@Composable
fun ColumnScope.TournamentsSection(tours: List<TourItem>?, error: String?, profile: ProfileAction?, open: (String) -> Unit) {
  Scroll {
    when {
      tours == null && profile != null -> ProfileNeeded(error.orEmpty(), profile)
      tours == null -> SectionNote(error ?: "Cargando torneos…")
      tours.isEmpty() -> SectionNote("No hay torneos.")
      else -> tours.forEach { WideTournamentCard(it) { open(it.id) } }
    }
  }
}

@Composable
private fun ColumnScope.ProfileNeeded(text: String, profile: ProfileAction) {
  SectionNote(text)
  Button(onClick = profile.go, Modifier.align(Alignment.CenterHorizontally)) { Text(profile.label) }
}

@Composable
private fun SectionNote(text: String) {
  Text(text, Modifier.fillMaxWidth().padding(24.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
fun ColumnScope.GamesSection(ongoing: List<OngoingGame>, history: List<HistoryItem>?, openGame: (String) -> Unit, openHistory: (String) -> Unit) {
  var tab by remember { mutableIntStateOf(if (ongoing.isEmpty()) 1 else 0) }
  PrimaryTabRow(selectedTabIndex = tab) {
    Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("En curso (${ongoing.size})") })
    Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Históricas") })
  }
  Scroll {
    if (tab == 0) {
      if (ongoing.isEmpty()) SectionNote("No tienes partidas en curso.")
      ongoing.forEach { WideGameCard(it) { openGame(it.id) } }
    } else when {
      history == null -> SectionNote("Buscando tus partidas…")
      history.isEmpty() -> SectionNote("Aún no has terminado partidas.")
      else -> history.forEach { HistoryRow(it) { openHistory(it.key) } }
    }
  }
}

@Composable
private fun HistoryRow(h: HistoryItem, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  Surface(onClick = onClick, color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.width(6.dp).fillMaxHeight().background(h.won?.let { if (it) WIN else LOSS } ?: Color.Transparent))
      Row(Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(h.title, fontWeight = FontWeight.Bold, maxLines = 1)
          Text(h.detail, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant, maxLines = 1)
        }
        Text(h.score, fontWeight = FontWeight.Black, fontSize = 17.sp, maxLines = 1)
      }
    }
  }
}

private val WIN = Color(0xFF4CAF6E)

private val LOSS = Color(0xFFD9534F)

private val TILE = Color(0xFFF5E6CC)

private val INK = Color(0xFF2A140C)

@Composable
fun ColumnScope.MinigamesSection(games: List<MinigameItem>) {
  Scroll {
    games.chunked(2).forEach { pair ->
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        pair.forEach { MinigameSquare(it, Modifier.weight(1f)) }
        if (pair.size == 1) Box(Modifier.weight(1f))
      }
    }
  }
}

@Composable
private fun MinigameSquare(m: MinigameItem, modifier: Modifier) {
  val colors = MaterialTheme.colorScheme
  val shape = RoundedCornerShape(20.dp)
  Column(
    modifier.aspectRatio(1f).background(colors.surfaceVariant, shape).border(BorderStroke(1.dp, colors.outlineVariant), shape)
      .clickable(onClick = m.open).padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    BigTile(m.letter, m.value)
    Text(m.name, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 2, textAlign = TextAlign.Center)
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
fun ColumnScope.PeopleSection(ranking: List<RankItem>?, error: String?, query: String, onQuery: (String) -> Unit, me: String, open: (RankItem) -> Unit) {
  OutlinedTextField(query, onQuery, Modifier.fillMaxWidth(), placeholder = { Text("Buscar jugador") }, singleLine = true)
  Scroll {
    when {
      ranking == null -> SectionNote(error ?: "Cargando…")
      ranking.isEmpty() -> SectionNote("Nadie con ese nombre.")
      else -> ranking.forEachIndexed { i, r -> RankRow(i + 1, r, r.name == me) { open(r) } }
    }
  }
}

@Composable
private fun RankRow(place: Int, r: RankItem, mine: Boolean, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  Surface(onClick = onClick, color = if (mine) colors.primaryContainer else colors.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
      Text("$place", Modifier.width(40.dp), fontWeight = FontWeight.Black, fontSize = 18.sp, color = medal(place) ?: colors.onSurfaceVariant, maxLines = 1, softWrap = false)
      PersonAvatar(r.name, r.country)
      NameFlag(r.name, r.country, Modifier.weight(1f))
      Column(horizontalAlignment = Alignment.End) {
        Text("${r.wins}", fontWeight = FontWeight.Black, fontSize = 18.sp)
        Text("de ${r.games}", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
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
