package app.lexico.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.lexico.game.Lexico
import app.lexico.game.modes.classic.ClassicGame
import app.lexico.game.modes.classic.ClassicRemote
import app.lexico.menu.ThemeState
import app.lexico.online.Online
import app.lexico.online.TourGameSnap
import app.lexico.ui.common.OnlineWaitScreen
import kotlinx.coroutines.delay

private const val REFRESH_MS = 15_000L
private const val TITLE = "Partida del torneo"

@Composable
internal fun TourGameRoute(screen: Screen.TourGame, lexico: Lexico, nav: Navigator, themes: ThemeState) {
  val online = rememberOnline()
  val lobby by rememberClient(lexico).lobby.collectAsState()
  val snap by produceState<Result<TourGameSnap>?>(null, screen) { refreshEvery { value = keepLast(value, loadSnap(online, screen)) } }
  val game = rememberWatched(lexico, snap?.getOrNull()?.save)
  val shown = game ?: return OnlineWaitScreen(TITLE, snap?.exceptionOrNull()?.message ?: "Cargando la partida…", snap?.isFailure == true, nav::back)
  ProvidePhotos(online, lobby) {
    WatchedGame(shown, snap?.getOrNull()?.names.orEmpty(), emptyList(), themes, WatchExits(nav::back, nav, lexico.finishedGames), blind = true)
  }
}

private suspend fun refreshEvery(load: suspend () -> Unit) {
  while (true) {
    load()
    delay(REFRESH_MS)
  }
}

private fun keepLast(old: Result<TourGameSnap>?, new: Result<TourGameSnap>): Result<TourGameSnap> =
  if (new.isFailure && old?.isSuccess == true) old else new

private suspend fun loadSnap(online: Online, screen: Screen.TourGame): Result<TourGameSnap> =
  online.account.token()?.let { online.api.tourGame(it, screen.tour, screen.id) } ?: Result.failure(Exception(NO_ONLINE_PROFILE))

@Composable
private fun rememberWatched(lexico: Lexico, save: String?): ClassicGame? {
  var game by remember { mutableStateOf<ClassicGame?>(null) }
  LaunchedEffect(save) {
    val current = game
    when {
      save == null -> Unit
      current == null -> game = lexico.joinOnline(save, true, NoRemote, watching = true)
      current.state.value.result == null -> current.mirror(save, false)
    }
  }
  DisposableEffect(Unit) { onDispose { game?.close() } }
  return game
}

private object NoRemote : ClassicRemote {
  override fun move(input: String) {}
  override fun pause() {}
  override fun resume() {}
}
