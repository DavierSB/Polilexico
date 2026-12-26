package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class TourStanding(
  val name: String, val country: String, val points: Double, val played: Int, val left: Int,
  val berger: Double, val spread: Int, val champion: Boolean,
)

data class TourPlayer(val name: String, val country: String)

data class TourMatch(
  val id: String, val a: Int, val b: Int, val leg: Int, val scoreA: Int, val scoreB: Int, val result: String, val reason: String, val aToMove: Boolean,
  val view: Boolean = false,
) {
  val done: Boolean get() = result.isNotEmpty()

  fun pointsOf(side: Int): String = when {
    !done -> "·"
    result == "none" -> "½"
    (result == "a") == (side == a) -> "1"
    else -> "0"
  }
}

data class TourDetail(val item: TourItem, val players: List<TourPlayer>, val standings: List<TourStanding>, val games: List<TourMatch>)

class TourActions(val join: () -> Unit, val leave: () -> Unit, val openGame: (String) -> Unit, val back: () -> Unit, val watchGame: (String) -> Unit = {})

@Composable
fun TournamentScreen(detail: TourDetail?, error: String?, me: String, busy: Boolean, actions: TourActions) {
  var tab by rememberSaveable { mutableIntStateOf(0) }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Header(detail?.item?.name ?: "Torneo", actions.back) {
      TourRulesButton()
      detail?.item?.let { OptionsMenu(it, busy, actions) }
    }
    when {
      detail != null -> TournamentBody(detail, error, me, busy, actions, tab) { tab = it }
      error != null -> Text(error, color = MaterialTheme.colorScheme.error)
      else -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
    }
  }
}

@Composable
private fun ColumnScope.TournamentBody(detail: TourDetail, error: String?, me: String, busy: Boolean, actions: TourActions, tab: Int, pick: (Int) -> Unit) {
  TourSummaryLine(detail.item)
  TourScheduleLine(detail.item)
  EnrollButton(detail.item, busy, actions)
  FailureDialog(error, busy)
  PrimaryTabRow(selectedTabIndex = tab) {
    listOf("Tabla", "Cuadro", "Partidas").forEachIndexed { i, name -> Tab(selected = tab == i, onClick = { pick(i) }, text = { Text(name) }) }
  }
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    when (tab) {
      0 -> StandingsTable(detail.standings, me)
      1 -> CrossTable(detail)
      else -> MatchList(detail, me, actions)
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TourSummaryLine(t: TourItem) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
      summaryStats(t).forEach { (value, label) -> SummaryStat(value, label) }
    }
    val (fill, ink) = statusColors(t)
    SummaryChip(tourKind(t), fill, ink)
  }
}

private fun summaryStats(t: TourItem): List<Pair<String, String>> = when {
  t.joined && t.myPlace > 0 && t.players >= 4 -> myStats(t)
  t.ended && t.champion.isNotEmpty() -> listOf("🏆" to t.champion)
  t.open -> listOf("${t.players}" to "de $TOUR_MAX inscritos")
  else -> listOf("${t.players}" to "jugadores")
}

private fun myStats(t: TourItem): List<Pair<String, String>> = listOfNotNull(
  pointsText(t.myPoints) to "ptos",
  if (t.myPlayed > 0) "${t.myPlace}.º" to "lugar" else null,
  if (t.ended) null else "${t.myLeft}" to "por jugar",
  if (t.ended && t.champion.isNotEmpty()) "🏆" to t.champion else null,
)

@Composable
private fun SummaryStat(value: String, label: String) {
  Row {
    Text(value, Modifier.alignByBaseline(), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
    Text(label, Modifier.alignByBaseline().padding(start = 4.dp), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun statusColors(t: TourItem): Pair<Color, Color> = when {
  t.test -> DRAW to DRAW_INK
  t.ended -> MaterialTheme.colorScheme.surfaceContainerHighest to MaterialTheme.colorScheme.onSurface
  t.open && t.players < 4 -> WIN to Color.White
  else -> PLAYING to Color.White
}

@Composable
private fun SummaryChip(text: String, fill: Color, ink: Color) {
  Text(text, Modifier.background(fill, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 3.dp),
    color = ink, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, maxLines = 1)
}

@Composable
private fun EnrollButton(t: TourItem, busy: Boolean, actions: TourActions) {
  var testing by remember { mutableStateOf(false) }
  when {
    t.test && !t.joined -> OutlinedButton(onClick = { testing = true }, Modifier.fillMaxWidth()) { Text("Inscribirme") }
    t.open && !t.joined -> Button(onClick = actions.join, Modifier.fillMaxWidth(), enabled = !busy) { Text("Inscribirme") }
  }
  if (testing) NoticeDialog("Estamos haciendo pruebas") { testing = false }
}

@Composable
private fun OptionsMenu(t: TourItem, busy: Boolean, actions: TourActions) {
  var expanded by remember { mutableStateOf(false) }
  var step by remember { mutableIntStateOf(0) }
  if (!t.joined || !t.open || t.players >= 4) return
  Box {
    TextButton(onClick = { expanded = true }, Modifier.height(36.dp), enabled = !busy, contentPadding = PaddingValues(horizontal = 8.dp)) {
      Text("Opciones", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      DropdownMenuItem(text = { Text("Retirarse") }, onClick = { expanded = false; step = 1 })
    }
  }
  if (step > 0) WithdrawDialog(step, t.name, { if (step == 1) step = 2 else { step = 0; actions.leave() } }) { step = 0 }
}

@Composable
private fun FailureDialog(error: String?, busy: Boolean) {
  var closed by remember(error, busy) { mutableStateOf(false) }
  if (error != null && !busy && !closed) NoticeDialog(error) { closed = true }
}

@Composable
private fun NoticeDialog(text: String, close: () -> Unit) {
  AlertDialog(onDismissRequest = close, text = { Text(text) }, confirmButton = { TextButton(onClick = close) { Text("Entendido") } })
}

@Composable
private fun WithdrawDialog(step: Int, name: String, confirm: () -> Unit, close: () -> Unit) {
  AlertDialog(
    onDismissRequest = close, title = { Text(if (step == 1) "¿Seguro que deseas retirarte?" else "¿De verdad te retiras?") },
    text = { Text("Perderás tu plaza en $name y se borrarán tus partidas del torneo.") },
    confirmButton = { Button(onClick = confirm) { Text("Retirarme") } }, dismissButton = { TextButton(onClick = close) { Text("Cancelar") } },
  )
}

@Composable
private fun StandingsTable(rows: List<TourStanding>, me: String) {
  TableRow("", "Jugador", "Pts", "SB", "Dif", header = true)
  rows.forEachIndexed { i, r -> StandingRow(i + 1, r, r.name == me) }
}

@Composable
private fun StandingRow(place: Int, r: TourStanding, mine: Boolean) {
  val colors = MaterialTheme.colorScheme
  Surface(color = if (mine) colors.primaryContainer else colors.surfaceVariant, shape = RoundedCornerShape(12.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
      Text("$place", Modifier.width(22.dp), fontWeight = FontWeight.Black)
      PersonAvatar(r.name, r.country, size = 32.dp)
      Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
        NameFlag(r.name, r.country, Modifier.weight(1f, fill = false))
        if (r.champion) Text(" 🏆")
      }
      Cell(pointsText(r.points), 34.dp, bold = true)
      Cell(pointsText(r.berger), 34.dp)
      Cell(signed(r.spread), 44.dp)
    }
  }
}

private fun signed(n: Int): String = if (n > 0) "+$n" else "$n"

@Composable
private fun TableRow(place: String, name: String, points: String, berger: String, spread: String, header: Boolean) {
  val style = MaterialTheme.typography.labelMedium
  Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
    Text(place, Modifier.width(22.dp), style = style)
    Text(name, Modifier.weight(1f).padding(start = 40.dp), style = style, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Cell(points, 34.dp, header)
    Cell(berger, 34.dp, header)
    Cell(spread, 44.dp, header)
  }
}

@Composable
private fun Cell(text: String, width: Dp, bold: Boolean = false) {
  Text(text, Modifier.width(width), textAlign = TextAlign.End, fontWeight = if (bold) FontWeight.Bold else null, maxLines = 1, fontSize = 14.sp)
}

@Composable
private fun CrossTable(detail: TourDetail) {
  BoxWithConstraints {
    val count = detail.players.size
    val compact = NAME_WIDTH + (CELL_WIDTH + CELL_GAP) * count > maxWidth
    val layout = if (compact) CrossLayout(COMPACT_NAME_WIDTH, ((maxWidth - COMPACT_NAME_WIDTH) / count - CELL_GAP).coerceIn(MIN_CELL, CELL_WIDTH), true)
    else CrossLayout(NAME_WIDTH, CELL_WIDTH, false)
    CrossGrid(detail, layout)
  }
}

private data class CrossLayout(val name: Dp, val cell: Dp, val compact: Boolean)

@Composable
private fun CrossGrid(detail: TourDetail, layout: CrossLayout) {
  Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(CELL_GAP)) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
      Box(Modifier.width(layout.name))
      detail.players.indices.forEach { Text("${it + 1}", Modifier.width(layout.cell), textAlign = TextAlign.Center, fontSize = 13.sp, fontWeight = FontWeight.Bold) }
    }
    detail.players.forEachIndexed { row, p -> CrossRow(row, p, detail, layout) }
  }
}

@Composable
private fun CrossRow(row: Int, p: TourPlayer, detail: TourDetail, layout: CrossLayout) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CELL_GAP)) {
    Text("${row + 1}. ${flagOf(p.country)} ${p.name}", Modifier.width(layout.name), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    detail.players.indices.forEach { col ->
      val points = pairPoints(detail.games, row, col)
      when {
        col == row -> SelfCell(layout.cell)
        layout.compact -> TotalCell(points, layout.cell)
        else -> PairCell(points, layout.cell)
      }
    }
  }
}

private fun pairPoints(games: List<TourMatch>, row: Int, col: Int): List<String> =
  games.filter { (it.a == row && it.b == col) || (it.a == col && it.b == row) }.sortedBy { it.leg }.map { it.pointsOf(row) }

@Composable
private fun SelfCell(width: Dp) {
  Box(Modifier.width(width).height(CELL_HEIGHT).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), CELL_SHAPE))
}

@Composable
private fun PairCell(points: List<String>, width: Dp) {
  Row(Modifier.width(width).height(CELL_HEIGHT), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
    points.forEach { GameBox(it) }
  }
}

@Composable
private fun TotalCell(points: List<String>, width: Dp) {
  val played = points.filter { it != "·" }
  val total = played.sumOf { valueOf(it) }
  val (fill, ink) = totalColors(total, played.size, points.size)
  Box(Modifier.width(width).height(CELL_HEIGHT).background(fill, CELL_SHAPE), contentAlignment = Alignment.Center) {
    Text(if (played.isEmpty()) "·" else pointsText(total), color = ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
  }
}

private fun valueOf(points: String): Double = when (points) {
  "1" -> 1.0
  "½" -> 0.5
  else -> 0.0
}

@Composable
private fun totalColors(total: Double, played: Int, games: Int): Pair<Color, Color> {
  val done = played == games
  val even = MaterialTheme.colorScheme.onSurfaceVariant
  return when {
    played == 0 -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    total * 2 > played -> if (done) WIN to Color.White else WIN.copy(alpha = 0.45f) to MaterialTheme.colorScheme.onSurface
    total * 2 < played -> if (done) LOSS to Color.White else LOSS.copy(alpha = 0.45f) to MaterialTheme.colorScheme.onSurface
    else -> even.copy(alpha = if (done) 0.55f else 0.3f) to MaterialTheme.colorScheme.onSurface
  }
}

@Composable
private fun RowScope.GameBox(points: String) {
  val (fill, ink) = gameColors(points)
  Box(Modifier.weight(1f).fillMaxHeight().background(fill, CELL_SHAPE), contentAlignment = Alignment.Center) {
    Text(points, color = ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
  }
}

@Composable
private fun gameColors(points: String): Pair<Color, Color> = when (points) {
  "1" -> WIN to Color.White
  "0" -> LOSS to Color.White
  "½" -> DRAW to DRAW_INK
  else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
}

private val NAME_WIDTH = 130.dp
private val CELL_WIDTH = 52.dp
private val CELL_HEIGHT = 32.dp
private val CELL_GAP = 4.dp
private val COMPACT_NAME_WIDTH = 92.dp
private val MIN_CELL = 24.dp
private val PLAYING = Color(0xFF1565C0)
private val CELL_SHAPE = RoundedCornerShape(8.dp)
private val WIN = Color(0xFF2E7D32)
private val LOSS = Color(0xFFC62828)
private val DRAW = Color(0xFFF9A825)
private val DRAW_INK = Color(0xFF1C1B1F)

@Composable
private fun MatchList(detail: TourDetail, me: String, actions: TourActions) {
  val mine = detail.players.indexOfFirst { it.name == me }
  detail.games.sortedWith(compareBy({ it.done }, { !(it.a == mine || it.b == mine) })).forEach { g ->
    val involved = g.a == mine || g.b == mine
    MatchRow(g, detail.players, involved, matchOpener(g, involved, actions))
  }
}

private fun matchOpener(g: TourMatch, involved: Boolean, actions: TourActions): (() -> Unit)? = when {
  involved && !g.done -> { { actions.openGame(g.id) } }
  g.view -> { { actions.watchGame(g.id) } }
  else -> null
}

@Composable
private fun MatchRow(g: TourMatch, players: List<TourPlayer>, mine: Boolean, onClick: (() -> Unit)?) {
  val a = players.getOrNull(g.a) ?: return
  val b = players.getOrNull(g.b) ?: return
  val colors = MaterialTheme.colorScheme
  Surface(onClick = { onClick?.invoke() }, enabled = onClick != null, color = if (mine) colors.primaryContainer else Color.Transparent, shape = RoundedCornerShape(12.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
      NameFlag(a.name, a.country, Modifier.weight(1f))
      Text("${g.scoreA} – ${g.scoreB}", fontWeight = FontWeight.Black)
      NameFlag(b.name, b.country, Modifier.weight(1f))
      Text(matchState(g), style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
    }
  }
}

private fun matchState(g: TourMatch): String = when {
  g.reason == "adjudicated" -> "Adjudicada"
  g.done -> "Final"
  g.leg == 2 -> "Vuelta"
  else -> "Ida"
}
