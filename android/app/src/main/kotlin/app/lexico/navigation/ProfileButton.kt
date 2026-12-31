package app.lexico.navigation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.lexico.game.Lexico
import app.lexico.online.Lobby
import app.lexico.online.OnlineSession
import app.lexico.online.RecordHolder
import app.lexico.online.RecordPeriod
import app.lexico.ui.common.MessagesButton
import app.lexico.ui.common.RecordItem
import app.lexico.ui.common.RecordPage
import app.lexico.ui.common.RecordsDialog
import androidx.compose.material3.IconButton
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import app.lexico.ui.common.PersonAvatar

@Composable
internal fun AccountButtons(session: OnlineSession, lexico: Lexico, records: Boolean, onGame: (Screen) -> Unit, onOpen: () -> Unit) {
  if (records) RecordsButton(onGame)
  HeaderMessages(lexico)
  ProfileButton(session, onOpen)
}

@Composable
internal fun RecordsButton(onGame: (Screen) -> Unit) {
  val online = rememberOnline()
  var open by remember { mutableStateOf(false) }
  TextButton(onClick = { open = true }) { Text("Records") }
  if (!open) return
  val loaded by produceState<Result<List<RecordPeriod>>?>(null) { value = online.api.records() }
  ProvidePhotos(online, Lobby()) {
    RecordsDialog(loaded?.getOrNull()?.map { recordPage(it, onGame) }, loaded?.exceptionOrNull()?.message) { open = false }
  }
}

private fun recordPage(p: RecordPeriod, onGame: (Screen) -> Unit): RecordPage =
  RecordPage(p.label, p.holders.map { it?.let { h -> recordItem(h, onGame) } })

private fun recordItem(h: RecordHolder, onGame: (Screen) -> Unit): RecordItem =
  RecordItem(h.name, h.country, h.value, h.word, h.game?.let { id -> { onGame(Screen.RecordReview(id)) } })

@Composable
private fun HeaderMessages(lexico: Lexico) {
  val client = rememberClient(lexico)
  val inbox by client.inbox.collectAsState()
  val lobby by client.lobby.collectAsState()
  val composer = remember { Composer() }
  MessagesButton(inbox.size) { composer.write() }
  ComposerDialogs(client, contacts(lobby, emptyList(), emptyList()), null, composer)
}

@Composable
internal fun ProfileButton(session: OnlineSession, onOpen: () -> Unit) {
  ProvidePhotos(rememberOnline(), Lobby()) {
    Box(Modifier.size(40.dp).clip(CircleShape).clickable(onClick = onOpen), contentAlignment = Alignment.Center) {
      PersonAvatar(session.name, session.country, highlighted = true, size = 32.dp)
    }
  }
}

internal val Screen.showsProfile: Boolean
  get() = this is Screen.Play
