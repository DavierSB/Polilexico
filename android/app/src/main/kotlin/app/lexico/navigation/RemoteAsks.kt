package app.lexico.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import app.lexico.online.OnlineClient
import app.lexico.ui.common.AdjournAskDialog
import app.lexico.ui.common.Bulletin
import app.lexico.ui.common.ResumeAskDialog

@Composable
internal fun RemoteAsks(nav: Navigator, modifier: Modifier = Modifier) {
  val online = rememberOnline()
  val client by online.current.collectAsState()
  client?.let { ProvidePhotos(online, it.lobby.collectAsState().value) { Asks(it, nav, modifier) } }
}

@Composable
private fun Asks(client: OnlineClient, nav: Navigator, modifier: Modifier) {
  val room by client.room.collectAsState()
  val adjourn by client.adjournAsk.collectAsState()
  val resume by client.resumeAsk.collectAsState()
  val bulletin by client.bulletin.collectAsState()
  adjourn?.takeIf { it.code.isNotEmpty() && it.code != room?.id }?.let {
    AdjournAskDialog(it.name, onAccept = { client.answerAdjourn(true) }, onDecline = { client.answerAdjourn(false) })
  }
  resume?.let {
    ResumeAskDialog(it.name, it.country, onAccept = { client.answerResume(true); if (nav.current != Screen.OnlinePlay) nav.go(Screen.OnlinePlay) }) {
      client.answerResume(false)
    }
  }
  bulletin?.let { Bulletin(it, client::dismissBulletin, modifier) }
}
