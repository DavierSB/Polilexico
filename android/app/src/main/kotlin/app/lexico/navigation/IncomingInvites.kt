package app.lexico.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.lexico.online.Lobby
import app.lexico.online.Online
import app.lexico.online.OnlineClient
import app.lexico.online.RoomInfo
import app.lexico.online.Seek
import app.lexico.ui.common.ConfirmDialog
import app.lexico.ui.common.InviteCard
import app.lexico.ui.common.flagOf

@Composable
internal fun IncomingInvites(nav: Navigator, refuse: Boolean, modifier: Modifier = Modifier) {
  val online = rememberOnline()
  val client by online.current.collectAsState()
  client?.let { Invites(online, it, nav, refuse, modifier) }
}

@Composable
private fun Invites(online: Online, client: OnlineClient, nav: Navigator, refuse: Boolean, modifier: Modifier) {
  val lobby by client.lobby.collectAsState()
  val room by client.room.collectAsState()
  val invite = lobby.invites.firstOrNull() ?: return DuplicateOffer(online, client, nav, refuse, modifier)
  if (refuse && !invite.resume) return LaunchedEffect(invite.id) { client.decline(invite) }
  if (!canInvite(nav.current, room)) return
  ProvidePhotos(online, lobby) { InviteProfiles(online, client, lobby, nav) { Invite(client, invite, nav, modifier) } }
}

@Composable
private fun Invite(client: OnlineClient, invite: Seek, nav: Navigator, modifier: Modifier) {
  var confirming by remember(invite.id) { mutableStateOf(false) }
  val accept = { confirming = false; client.accept(invite); nav.go(Screen.OnlinePlay) }
  InviteCard(seekItem(invite), onAccept = { if (nav.current.isGame && nav.current != Screen.OnlinePlay) confirming = true else accept() }, onDecline = { client.decline(invite) }, modifier)
  if (confirming) ConfirmDialog(LEAVE_GAME, yes = "Aceptar", no = "Cancelar", onYes = accept) { confirming = false }
}

@Composable
private fun DuplicateOffer(online: Online, client: OnlineClient, nav: Navigator, refuse: Boolean, modifier: Modifier) {
  val lobby by client.lobby.collectAsState()
  val room by client.room.collectAsState()
  val code by client.offer.collectAsState()
  val seek = lobby.seeks.find { it.id == code } ?: return
  if (refuse || !canInterrupt(nav.current, room) || nav.current.isGame) return
  val join = { client.dismissOffer(); client.accept(seek); nav.go(Screen.OnlinePlay) }
  ProvidePhotos(online, lobby) {
    InviteProfiles(online, client, lobby, nav) {
      InviteCard(
        seekItem(seek), onAccept = join, onDecline = client::dismissOffer, modifier,
        title = "${seek.host} ${flagOf(seek.country)} creó una duplicada", labels = "Ahora no" to "Unirse",
      )
    }
  }
}

@Composable
private fun InviteProfiles(online: Online, client: OnlineClient, lobby: Lobby, nav: Navigator, content: @Composable () -> Unit) {
  val composer = remember { Composer() }
  ProfileHost(online, ProfileContext(client, composer, nav::go, inGame = true)) {
    content()
    ComposerDialogs(client, contacts(lobby, emptyList(), emptyList()), null, composer)
  }
}

private fun canInvite(screen: Screen, room: RoomInfo?): Boolean = !screen.isNearby && (room == null || room.watching || !room.duplicate)

private fun canInterrupt(screen: Screen, room: RoomInfo?): Boolean =
  screen != Screen.OnlinePlay && !screen.isNearby && (room == null || room.watching)

private val Screen.isNearby: Boolean get() = this is Screen.WifiHost || this is Screen.WifiJoin || this is Screen.DuplicateWifiHost ||
  this is Screen.DuplicateWifiJoin || this is Screen.EndgameWifiHost || this is Screen.EndgameWifiJoin || this is Screen.RaceHost || this is Screen.RaceJoin

private const val LEAVE_GAME = "¿Dejar esta partida y aceptar el reto?"
