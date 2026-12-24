package app.lexico.mock

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import app.lexico.ui.common.NameFlag
import app.lexico.ui.common.PersonAvatar
import app.lexico.ui.common.PersonItem
import app.lexico.ui.common.SeekItem

data class OnlineData(val seeks: List<SeekItem>, val games: List<MockGame>, val people: List<PersonItem>)

fun onlineData(form: Int): OnlineData = when (form) {
  0 -> OnlineData(SEEKS, GAMES, FEW_PEOPLE)
  1 -> OnlineData(SEEKS + EXTRA_SEEKS, GAMES, MANY_PEOPLE)
  2 -> OnlineData(emptyList(), emptyList(), FEW_PEOPLE)
  3 -> OnlineData(SEEKS, GAMES, emptyList())
  else -> OnlineData(emptyList(), emptyList(), emptyList())
}

@Composable
fun OnlineScreen(form: Int, pending: (String) -> Unit, go: (String) -> Unit, toLocal: () -> Unit) {
  val data = onlineData(form)
  var person by remember { mutableStateOf<PersonItem?>(null) }
  person?.let { PersonDialog(it, pending) { person = null } }
  Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Offers(data.seeks, pending)
    Games(data.games, pending, go)
    People(data.people, data.seeks.isEmpty() && data.games.isEmpty(), toLocal) { person = it }
    MoreHead("Torneos (${TOURS.size})", null, "Ver todos") { go("Torneos") }
    CompactTournamentRow(pending)
  }
}

@Composable
private fun Offers(seeks: List<SeekItem>, pending: (String) -> Unit) {
  if (seeks.isEmpty()) return
  OffersHead()
  seeks.take(OFFERS_SHOWN).forEach { OfferRow(it.host, it.country, it.detail, if (it.to.isEmpty()) "Jugar" else "Aceptar") { pending("Jugar") } }
  if (seeks.size > OFFERS_SHOWN) SeeMore(seeks.size - OFFERS_SHOWN) { pending("Ver más ofertas") }
}

@Composable
private fun Games(games: List<MockGame>, pending: (String) -> Unit, go: (String) -> Unit) {
  if (games.isEmpty()) return
  MoreHead("En curso (${games.size})", games.count { it.myTurn }, "Ver todas") { go("Partidas") }
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(games) { SmallGameCard(it) { pending(it.rival) } } }
}

@Composable
private fun People(people: List<PersonItem>, alone: Boolean, toLocal: () -> Unit, pick: (PersonItem) -> Unit) {
  if (people.isEmpty() && !alone) return
  SectionHead("Conectados (${people.size})")
  if (people.isEmpty()) return NobodyCard(toLocal)
  LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(people) { PersonCard(it) { pick(it) } } }
}

@Composable
private fun NobodyCard(toLocal: () -> Unit) {
  Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(16.dp)) {
    Row(Modifier.fillMaxWidth().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
      androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_people), null, Modifier.size(32.dp), tint = SKY)
      Text("No hay nadie en línea", Modifier.weight(1f), fontWeight = FontWeight.Bold)
      Button(onClick = toLocal, contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Jugar contra un bot") }
    }
  }
}

private const val OFFERS_SHOWN = 2

private val SKY = androidx.compose.ui.graphics.Color(0xFF74ACDF)

@Composable
private fun MoreHead(title: String, mine: Int?, more: String, onMore: () -> Unit) {
  Row(Modifier.fillMaxWidth().clickable(onClick = onMore).padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, style = MaterialTheme.typography.labelLarge)
    mine?.let {
      Text("  ·  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
      TurnCount(it)
    }
    Row(Modifier.weight(1f)) {}
    Text("$more ›", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
  }
}

@Composable
private fun SectionHead(title: String) {
  Text(title, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge)
}

@Composable
private fun OffersHead() = SectionHead("Ofertas de partidas")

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
private fun PeopleColumns(people: List<PersonItem>, buttons: Boolean, pick: (String) -> Unit) {
  Column {
    people.chunked(2).forEach { pair ->
      Row {
        pair.forEach { PersonCell(it, buttons, Modifier.weight(1f)) { pick("Retar a ${it.name}") } }
        if (pair.size == 1) Row(Modifier.weight(1f)) {}
      }
    }
  }
}

@Composable
private fun PersonCell(p: PersonItem, button: Boolean, modifier: Modifier, onClick: () -> Unit) {
  Row(modifier.clickable(onClick = onClick).padding(vertical = 6.dp, horizontal = 2.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
    NameFlag(p.name, p.country, Modifier.weight(1f))
    CellStatus(p, button, onClick)
  }
}

@Composable
private fun CellStatus(p: PersonItem, button: Boolean, onClick: () -> Unit) {
  val small = Modifier.height(32.dp)
  val pad = PaddingValues(horizontal = 12.dp)
  when {
    p.busy && button -> OutlinedButton(onClick = onClick, small, contentPadding = pad) { Text("Ver") }
    p.busy -> Text("Ver", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    button -> Button(onClick = onClick, small, contentPadding = pad) { Text("Retar") }
  }
}

@Composable
private fun PersonCard(p: PersonItem, onClick: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  Surface(onClick = onClick, color = colors.surfaceVariant, shape = RoundedCornerShape(16.dp), modifier = Modifier.width(98.dp)) {
    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      PersonAvatar(p.name, p.country, size = 44.dp)
      NameFlag(p.name, p.country)
      CardAction(p, onClick)
    }
  }
}

@Composable
private fun CardAction(p: PersonItem, onClick: () -> Unit) {
  val modifier = Modifier.fillMaxWidth().height(32.dp)
  val pad = PaddingValues(horizontal = 8.dp)
  if (p.busy) OutlinedButton(onClick = onClick, modifier, contentPadding = pad) { Text("Ver") }
  else Button(onClick = onClick, modifier, contentPadding = pad) { Text("Retar") }
}

@Composable
private fun SeeMore(hidden: Int, onClick: () -> Unit) {
  OutlinedButton(onClick = onClick, Modifier.fillMaxWidth().height(40.dp)) { Text("Ver más ($hidden)") }
}

private const val FEW = 6

private const val SHOWN = 4

@Composable
private fun OfferRow(name: String, country: String, detail: String, action: String, onClick: () -> Unit) {
  Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(14.dp)) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
      PersonAvatar(name, country)
      Column(Modifier.weight(1f)) {
        NameFlag(name, country)
        Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Button(onClick = onClick) { Text(action) }
    }
  }
}
