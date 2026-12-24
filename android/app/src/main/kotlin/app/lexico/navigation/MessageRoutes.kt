package app.lexico.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.lexico.online.CorrMove
import app.lexico.online.Lobby
import app.lexico.online.OnlineClient
import app.lexico.online.Person
import app.lexico.ui.common.ChatBanner
import app.lexico.ui.common.ChatComposer
import app.lexico.ui.common.ChatHistoryDialog
import app.lexico.ui.common.ROOM_CONTACT
import app.lexico.ui.common.ChatContact
import app.lexico.ui.common.ChatLine
import app.lexico.ui.common.ChatPopup
import app.lexico.ui.common.ContactGroup
import app.lexico.ui.common.MoveBanner
import app.lexico.ui.common.MoveLine

private val WITH_COUNTRY = Regex("^(.*) \\(([A-Z]{2})\\)$")

@Stable
internal class Composer {
  var open by mutableStateOf(false)
  var preset by mutableStateOf<ChatContact?>(null)
  var history by mutableStateOf(false)

  fun write(to: ChatContact? = null) {
    preset = to
    open = true
  }
}

@Composable
internal fun MessageDialogs(client: OnlineClient, contacts: List<ChatContact>, fallback: ChatContact?, composer: Composer, play: (String) -> Unit) {
  val inbox by client.inbox.collectAsState()
  val notice = remember { ChatNotice() }
  LaunchedEffect(inbox.isEmpty()) { if (inbox.isEmpty()) notice.expanded = false }
  if (!composer.open) Incoming(client, inbox, notice, contacts, composer)
  if (!composer.open && inbox.isEmpty()) MoveNotices(client, play)
  ComposerDialogs(client, contacts, fallback, composer)
}

@Composable
private fun MoveNotices(client: OnlineClient, play: (String) -> Unit) {
  val moves by client.moves.collectAsState()
  var hidden by remember { mutableStateOf<CorrMove?>(null) }
  val last = moves.lastOrNull()
  if (last == null || last === hidden) return
  MoveBanner(MoveLine(last.name, last.country, moveText(last)), moves.size, { client.dropMove(last.code); play(last.code) }, client::closeMoves) { hidden = last }
}

internal fun moveText(m: CorrMove): String {
  val what = when (m.kind) {
    "start" -> "Empezó la partida"
    "end" -> when (m.result) { "win" -> "Ganaste"; "loss" -> "Perdiste"; else -> "Empate" }
    "play" -> "Jugó ${m.word} · ${m.points} pts"
    "exchange" -> if (m.tiles > 0) "Cambió ${m.tiles} fichas" else "Cambió fichas"
    "pass" -> "Pasó"
    "timeout" -> "No jugó a tiempo, te toca"
    else -> "Jugó"
  }
  return "$what · tú ${m.myScore} – ${m.rivalScore}"
}

@Stable
private class ChatNotice {
  var expanded by mutableStateOf(false)
  var hidden by mutableStateOf<ChatLine?>(null)

  fun banner(inbox: List<ChatLine>): Boolean = !expanded && inbox.lastOrNull().let { it != null && it !== hidden }
}

@Composable
private fun Incoming(client: OnlineClient, inbox: List<ChatLine>, notice: ChatNotice, contacts: List<ChatContact>, composer: Composer) {
  if (notice.banner(inbox)) ChatBanner(inbox, { notice.expanded = true }, client::closeChat) { notice.hidden = inbox.lastOrNull() }
  if (notice.expanded) ChatPopup(
    inbox, client::closeChat, onReply = { line -> client.closeChat(); composer.write(replyTo(line, contacts)) },
    onIgnoreUser = { client.ignorePerson(it.from, it.country) }, onIgnoreAll = { client.ignore(true) }, onHistory = { composer.history = true },
  )
}

@Composable
internal fun ComposerDialogs(client: OnlineClient, contacts: List<ChatContact>, fallback: ChatContact?, composer: Composer) {
  if (composer.open) Composing(client, contacts, fallback, composer) { composer.history = true }
  if (composer.history) ChatHistoryDialog(rememberOnline().chatLog.records.collectAsState().value) { composer.history = false }
}

@Composable
private fun Composing(client: OnlineClient, contacts: List<ChatContact>, fallback: ChatContact?, composer: Composer, onHistory: () -> Unit) {
  val ignoring by client.ignoring.collectAsState()
  val lastTo by client.lastTo.collectAsState()
  val room = contacts.find { it.group == ContactGroup.ROOM }
  val initial = composer.preset ?: room ?: lastTo?.let { last -> contacts.find { it.name == last.name && it.country == last.country } } ?: fallback
  ChatComposer(initial, contacts, ignoring, { to, text -> send(client, to, text) }, { client.ignore(false) }, onHistory) { composer.open = false }
}

private fun send(client: OnlineClient, to: ChatContact, text: String) =
  if (to.group == ContactGroup.ROOM) client.tellRoom(text) else client.tell(Person(to.name, to.country, false), text)

internal fun contacts(lobby: Lobby, rivals: List<String>, watchers: List<Person>): List<ChatContact> {
  val rivalNames = rivals.map(::plainName).toSet()
  return lobby.people.map { p ->
    val group = when {
      p.name in rivalNames -> ContactGroup.RIVALS
      watchers.any { it.name == p.name && it.country == p.country } -> ContactGroup.WATCHERS
      else -> ContactGroup.OTHERS
    }
    ChatContact(p.name, p.country, group)
  }.sortedWith(compareBy({ it.group.ordinal }, { it.name.lowercase() }))
}

internal fun plainName(seat: String): String = WITH_COUNTRY.matchEntire(seat)?.groupValues?.get(1) ?: seat

private fun replyTo(line: ChatLine, contacts: List<ChatContact>): ChatContact =
  if (line.room) ROOM_CONTACT else contacts.find { it.name == line.from && it.country == line.country } ?: ChatContact(line.from, line.country, ContactGroup.OTHERS)
