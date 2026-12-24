package app.lexico.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

data class ClassicLobbyState(
  val status: String?, val inRoom: Boolean, val offers: List<SeekItem>, val games: List<OngoingGame>, val people: List<PersonItem>,
  val tours: List<TourItem>, val adjourned: List<AdjournedItem>,
  val others: List<GameItem> = emptyList(),
)

class ClassicLobbyActions(
  val resume: () -> Unit, val accept: (String) -> Unit, val cancel: (String) -> Unit, val openGame: (String) -> Unit, val allGames: () -> Unit,
  val people: PeopleActions, val toLocal: () -> Unit, val openTour: (String) -> Unit, val allTours: () -> Unit,
  val resumeAdjourned: (String) -> Unit, val seenAdjourned: (String) -> Unit, val createDuplicate: () -> Unit,
)

val PEOPLE_SKY = Color(0xFF74ACDF)

val LocalShowLocalTab = compositionLocalOf<() -> Unit> { {} }

private const val OFFERS_SHOWN = 2

private const val OTHERS_SHOWN = 3

@Composable
fun ClassicLobby(state: ClassicLobbyState, actions: ClassicLobbyActions, duplicate: Boolean) {
  var person by remember { mutableStateOf<PersonItem?>(null) }
  val profiles = LocalProfileOpener.current
  person?.let { PersonDialog(it, actions.people) { person = null } }
  val pick = { p: PersonItem -> profiles?.open?.invoke(p.name, p.country) ?: run { person = p } }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Box(Modifier.weight(1f)) { LobbySections(state, actions, pick) }
    if (duplicate) Button(onClick = actions.createDuplicate, Modifier.fillMaxWidth()) { ButtonText("Crear duplicada") }
    else RandomRivalButton(state.people, actions.people)
  }
  PanelNotices(noticeState(state), noticeActions(actions))
}

@Composable
private fun RandomRivalButton(people: List<PersonItem>, actions: PeopleActions) {
  val free = people.filter { !it.busy }
  Button(onClick = { actions.challenge?.invoke(free.random()) }, Modifier.fillMaxWidth(), enabled = free.isNotEmpty()) { ButtonText("Jugar contra rival al azar") }
}

@Composable
private fun LobbySections(state: ClassicLobbyState, actions: ClassicLobbyActions, pick: (PersonItem) -> Unit) {
  val quiet = state.offers.isEmpty() && state.games.isEmpty() && state.others.isEmpty()
  FitColumn(10.dp) {
    LobbyStatus(state, actions)
    Offers(state.offers, actions)
    Games(state.games, actions)
    OthersGames(state.others, actions.people.watch)
    People(state.people, quiet, actions.toLocal, pick)
    Tours(state.tours, actions)
  }
}

private fun noticeState(state: ClassicLobbyState) = OnlinePanelState(state.status, state.inRoom, emptyList(), true, adjourned = state.adjourned)

private fun noticeActions(actions: ClassicLobbyActions) =
  OnlinePanelActions(actions.resume, {}, {}, actions.accept, resumeAdjourned = actions.resumeAdjourned, seenAdjourned = actions.seenAdjourned)

@Composable
private fun LobbyStatus(state: ClassicLobbyState, actions: ClassicLobbyActions) {
  state.status?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
  if (state.inRoom) Button(onClick = actions.resume, Modifier.fillMaxWidth().height(52.dp)) { Text("Volver a la partida") }
}

@Composable
private fun Offers(offers: List<SeekItem>, actions: ClassicLobbyActions) {
  var all by remember { mutableStateOf(false) }
  if (offers.isEmpty()) return
  SectionHead("Ofertas de partidas")
  offers.take(OFFERS_SHOWN).forEach { OfferRow(it, actions) }
  if (offers.size > OFFERS_SHOWN) SeeMore(offers.size - OFFERS_SHOWN) { all = true }
  if (all) OffersDialog(offers, actions) { all = false }
}

@Composable
private fun OffersDialog(offers: List<SeekItem>, actions: ClassicLobbyActions, close: () -> Unit) {
  AlertDialog(
    onDismissRequest = close, title = { Text("Ofertas de partidas") },
    text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) { offers.forEach { OfferRow(it, actions) } } },
    confirmButton = { TextButton(onClick = close) { Text("Cerrar") } },
  )
}

@Composable
private fun OfferRow(s: SeekItem, actions: ClassicLobbyActions) {
  val sent = s.mine && !s.duplicate
  val name = if (sent) s.to else s.host
  Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
      PersonAvatar(name, if (sent) "" else s.country)
      Column(Modifier.weight(1f)) {
        NameFlag(name, if (sent) "" else s.country)
        Text(if (s.duplicate) "Duplicada · ${s.detail}" else s.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
      }
      if (s.mine) OutlinedButton(onClick = { actions.cancel(s.id) }) { Text("Cancelar") }
      else Button(onClick = { actions.accept(s.id) }) { Text(if (s.duplicate) "Jugar" else "Aceptar") }
    }
  }
}

@Composable
private fun Games(games: List<OngoingGame>, actions: ClassicLobbyActions) {
  if (games.isEmpty()) return
  MoreHead("Tus partidas (${games.size})", games.count { it.myTurn }, "Ver todas", actions.allGames)
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(games) { SmallGameCard(it) { actions.openGame(it.id) } } }
}

@Composable
private fun OthersGames(games: List<GameItem>, watch: (String) -> Unit) {
  var all by remember { mutableStateOf(false) }
  if (games.isEmpty()) return
  SectionHead("Partidas en curso (${games.size})")
  games.take(OTHERS_SHOWN).forEach { CompactGameRow(it) { watch(it.id) } }
  if (games.size > OTHERS_SHOWN) SeeMore(games.size - OTHERS_SHOWN) { all = true }
  if (all) GamesDialog(games, { all = false; watch(it) }) { all = false }
}

@Composable
private fun People(people: List<PersonItem>, alone: Boolean, toLocal: () -> Unit, pick: (PersonItem) -> Unit) {
  if (people.isEmpty() && !alone) return
  SectionHead("Conectados (${people.size})")
  if (people.isEmpty()) return NobodyCard(toLocal)
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(people) { PersonCard(it) { pick(it) } } }
}

@Composable
private fun Tours(tours: List<TourItem>, actions: ClassicLobbyActions) {
  MoreHead("Torneos (${tours.size})", null, "Ver todos", actions.allTours)
  if (tours.isNotEmpty()) CompactTournamentRow(tours, actions.openTour)
}

@Composable
private fun NobodyCard(toLocal: () -> Unit) {
  Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
    Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
      Icon(painterResource(R.drawable.ic_people), null, Modifier.size(32.dp), tint = PEOPLE_SKY)
      Text("No hay nadie en línea", Modifier.weight(1f), fontWeight = FontWeight.Bold)
      Button(onClick = toLocal, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Jugar contra un bot") }
    }
  }
}

@Composable
private fun MoreHead(title: String, mine: Int?, more: String, onMore: () -> Unit) {
  Row(Modifier.fillMaxWidth().clickable(onClick = onMore).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    mine?.takeIf { it > 0 }?.let {
      Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
      TurnCount(it)
    }
    Box(Modifier.weight(1f))
    Text("$more ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
  }
}

@Composable
private fun SectionHead(title: String) {
  Text(title, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun TurnCount(mine: Int) {
  Text(
    buildAnnotatedString {
      withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)) { append("$mine") }
      append(" te toca")
    },
    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun PersonCard(p: PersonItem, onClick: () -> Unit) {
  Surface(onClick = onClick, color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.width(98.dp)) {
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      PersonAvatar(p.name, p.country, size = 44.dp)
      NameFlag(p.name, p.country)
      val modifier = Modifier.fillMaxWidth().height(32.dp)
      val pad = PaddingValues(horizontal = 8.dp)
      if (p.busy) OutlinedButton(onClick = onClick, modifier, contentPadding = pad) { Text("Ver") }
      else Button(onClick = onClick, modifier, contentPadding = pad) { Text("Retar") }
    }
  }
}

@Composable
private fun SeeMore(hidden: Int, onClick: () -> Unit) {
  OutlinedButton(onClick = onClick, Modifier.fillMaxWidth().height(40.dp)) { Text("Ver más ($hidden)") }
}

@Composable
fun PersonDialog(p: PersonItem, actions: PeopleActions, close: () -> Unit) {
  val act: (() -> Unit) -> Unit = { close(); it() }
  AlertDialog(
    onDismissRequest = close,
    title = {
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        PersonAvatar(p.name, p.country, size = 48.dp)
        NameFlag(p.name, p.country)
      }
    },
    text = { Text(if (p.busy) "Jugando una partida." else "Disponible", color = MaterialTheme.colorScheme.onSurfaceVariant) },
    confirmButton = {
      Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
        p.game?.let { id -> Button(onClick = { act { actions.watch(id) } }) { Text("Ver partida") } }
        actions.challenge?.let { challenge ->
          if (p.busy) OutlinedButton(onClick = { act { challenge(p) } }) { Text("Retar") }
          else Button(onClick = { act { challenge(p) } }) { Text("Retar") }
        }
        OutlinedButton(onClick = { act { actions.write(p) } }) { Text("Escribir") }
      }
    },
    dismissButton = { TextButton(onClick = close) { Text("Cerrar") } },
  )
}
