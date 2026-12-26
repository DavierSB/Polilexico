package app.lexico.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import app.lexico.online.Online
import app.lexico.online.OnlineClient
import app.lexico.online.OnlineEvent
import app.lexico.ui.common.TOUR_MAX
import app.lexico.ui.common.TourItem
import app.lexico.ui.common.TourPopup
import app.lexico.ui.common.TourPopupItem
import app.lexico.ui.common.atTourLimit
import kotlinx.coroutines.launch

@Composable
internal fun TourAnnouncement(nav: Navigator) {
  val online = rememberOnline()
  val client by online.current.collectAsState()
  client?.let { Announcement(online, it, nav) }
}

@Composable
private fun Announcement(online: Online, client: OnlineClient, nav: Navigator) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val connected by client.connected.collectAsState()
  val notices by client.tourPopups.collectAsState()
  var seen by remember { mutableStateOf(seenTours(context)) }
  val fresh by produceState<TourItem?>(null, connected) {
    if (connected) value = online.account.token()?.let { online.api.tournaments(it).getOrNull() }?.takeUnless(::atTourLimit)?.firstOrNull { announced(it) }
  }
  if (nav.current.isGame) return
  val tour = fresh?.takeIf { it.id !in seen }
  val mark = { tour?.let { seen = seen + it.id; saveSeen(context, seen) } }
  if (tour != null) return TourPopup(announcement(tour), enroll = {
    mark()
    scope.launch { online.account.token()?.let { online.api.joinTournament(it, tour.id) } }
    nav.go(Screen.Tournament(tour.id))
  }) { mark() }
  val notice = notices.firstOrNull() ?: return
  TourPopup(popupOf(notice), enroll = {}, close = client::dropTourPopup)
}

private fun announced(t: TourItem): Boolean = t.open && !t.test && !t.joined

private fun announcement(t: TourItem): TourPopupItem =
  TourPopupItem("a:${t.id}", "Comienza torneo ${t.name}", "Inscríbete: hasta $TOUR_MAX jugadores.", enroll = true)

private fun popupOf(e: OnlineEvent.TourNotice): TourPopupItem = TourPopupItem("${e.code}:${e.kind}", titleOf(e), textOf(e), enroll = false)

private fun titleOf(e: OnlineEvent.TourNotice): String = when (e.kind) {
  "started" -> "Empezó el torneo ${e.name}"
  "removed" -> "Fuera de ${e.name}"
  "ending" -> "${e.name} termina pronto"
  else -> "${e.name} terminó"
}

private fun textOf(e: OnlineEvent.TourNotice): String = when (e.kind) {
  "started" -> "Ya puedes jugar tus partidas."
  "final" -> e.text.substringAfter(": ").replaceFirstChar { it.uppercase() }
  else -> e.text
}

private const val PREFS = "tour_announcements"

private const val SEEN = "seen"

private fun seenTours(context: Context): Set<String> =
  context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(SEEN, emptySet()).orEmpty().toSet()

private fun saveSeen(context: Context, seen: Set<String>) =
  context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(SEEN, seen).apply()
