package app.lexico.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import app.lexico.game.Lexico
import app.lexico.game.storage.Mode
import app.lexico.games.finishedItem
import app.lexico.games.inProgressItem
import app.lexico.online.Lobby
import app.lexico.online.Online
import app.lexico.online.OnlineClient
import app.lexico.online.SESSION_EXPIRED
import app.lexico.ui.classic.BotPhoto
import app.lexico.ui.common.GamesSection
import app.lexico.ui.common.HistoryItem
import app.lexico.ui.common.HomeTab
import app.lexico.ui.common.LocalProfileOpener
import app.lexico.ui.common.MinigameItem
import app.lexico.ui.common.MinigamesSection
import app.lexico.ui.common.OngoingGame
import app.lexico.ui.common.PeopleSection
import app.lexico.ui.common.ProfileAction
import app.lexico.ui.common.BottomTabs
import app.lexico.ui.common.SectionFrame
import app.lexico.ui.common.TourActions
import app.lexico.ui.common.TourDetail
import app.lexico.ui.common.TourItem
import app.lexico.ui.common.TournamentScreen
import app.lexico.ui.common.TournamentsSection
import app.lexico.ui.common.ongoingOf
import app.lexico.ui.common.ongoingOrder
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val REFRESH_MS = 30_000L
internal const val NO_ONLINE_PROFILE = "Crea tu perfil en línea para ver los torneos."

internal val Screen.tab: HomeTab?
  get() = when (this) {
    Screen.People -> HomeTab.PEOPLE
    Screen.Minigames -> HomeTab.MINIGAMES
    Screen.Tournaments -> HomeTab.TOURNAMENTS
    Screen.Games -> HomeTab.GAMES
    Screen.WordSearch -> HomeTab.DICTIONARY
    else -> null
  }

internal fun tabScreen(tab: HomeTab): Screen = when (tab) {
  HomeTab.PEOPLE -> Screen.People
  HomeTab.MINIGAMES -> Screen.Minigames
  HomeTab.TOURNAMENTS -> Screen.Tournaments
  HomeTab.GAMES -> Screen.Games
  HomeTab.DICTIONARY -> Screen.WordSearch
}

internal fun openTab(nav: Navigator, tab: HomeTab) {
  val screen = tabScreen(tab)
  when {
    nav.current == screen -> Unit
    nav.current.tab != null -> nav.replace(screen)
    else -> nav.go(screen)
  }
}

@Composable
internal fun WithBottomTabs(tab: HomeTab, nav: Navigator, content: @Composable () -> Unit) {
  Column(Modifier.fillMaxSize()) {
    Box(Modifier.weight(1f)) { content() }
    BottomTabs(tab) { openTab(nav, it) }
  }
}

@Composable
internal fun TournamentsRoute(nav: Navigator) {
  val tours = rememberTours()
  val account = rememberOnline().account
  val session by account.session.collectAsState()
  val error = tours?.exceptionOrNull()?.message
  val profile = when {
    session == null -> ProfileAction("Crear perfil") { nav.go(Screen.OnlineAccount) }
    error == SESSION_EXPIRED -> ProfileAction("Entrar") { account.logOut(); nav.go(Screen.OnlineLogIn) }
    else -> null
  }
  SectionFrame(HomeTab.TOURNAMENTS, nav::back, { openTab(nav, it) }) {
    TournamentsSection(tours?.getOrNull(), error, profile) { nav.go(Screen.Tournament(it)) }
  }
}

@Composable
internal fun rememberTours(): Result<List<TourItem>>? {
  val online = rememberOnline()
  val session by online.account.session.collectAsState()
  val client by online.current.collectAsState()
  val tick = client?.tourTick?.collectAsState()?.value ?: 0
  val tours by produceState<Result<List<TourItem>>?>(null, session, tick) {
    while (true) {
      val token = online.account.token()
      value = token?.let { online.api.tournaments(it) } ?: Result.failure(Exception(NO_ONLINE_PROFILE))
      if (token == null) break
      delay(REFRESH_MS)
    }
  }
  return tours
}

@Composable
internal fun TournamentRoute(screen: Screen.Tournament, lexico: Lexico, nav: Navigator) {
  val online = rememberOnline()
  val client = rememberClient(lexico)
  val lobby by client.lobby.collectAsState()
  val session by online.account.session.collectAsState()
  val tourTick by client.tourTick.collectAsState()
  var reload by remember { mutableStateOf(0) }
  var busy by remember { mutableStateOf(false) }
  var failure by remember { mutableStateOf<String?>(null) }
  val detail by produceState<Result<TourDetail>?>(null, screen.id, reload, lobby, tourTick) { value = freshest(value, loadTour(online, screen.id)) }
  val scope = rememberCoroutineScope()
  val act = { call: suspend (String) -> Result<Unit> ->
    scope.launch {
      busy = true
      failure = online.account.token()?.let { call(it).exceptionOrNull()?.message } ?: NO_ONLINE_PROFILE
      busy = false
      reload++
    }
    Unit
  }
  ProvidePhotos(online, lobby) {
    TournamentScreen(
      detail?.getOrNull(), failure ?: detail?.exceptionOrNull()?.message, session?.name.orEmpty(), busy,
      TourActions(
        join = { act { online.api.joinTournament(it, screen.id) } }, leave = { act { online.api.leaveTournament(it, screen.id) } },
        openGame = { id -> openOnlineGame(client, lobby, id, nav) }, back = nav::back,
        watchGame = { id -> nav.go(Screen.TourGame(screen.id, id)) },
      ),
    )
  }
}

private fun freshest(old: Result<TourDetail>?, new: Result<TourDetail>): Result<TourDetail> =
  if (new.isFailure && old?.isSuccess == true) old else new

private suspend fun loadTour(online: Online, id: String): Result<TourDetail> =
  online.account.token()?.let { online.api.tournament(it, id) } ?: Result.failure(Exception(NO_ONLINE_PROFILE))

internal fun openOnlineGame(client: OnlineClient, lobby: Lobby, id: String, nav: Navigator) {
  lobby.live.find { it.id == id }?.let { client.reopen(id); nav.go(Screen.OnlinePlay); return }
  lobby.adjourned.find { it.id == id }?.let { resumeOrAsk(client, it, nav) }
}

@Composable
internal fun GamesRoute(lexico: Lexico, nav: Navigator) {
  val online = rememberOnline()
  val client = rememberClient(lexico)
  val lobby by client.lobby.collectAsState()
  val saved = remember { lexico.savedGames.list().filter { it.mode == Mode.CLASSIC } }
  val bots = remember(saved) { saved.mapNotNull { botGame(lexico, it) } }
  val history by produceState<List<HistoryItem>?>(null) {
    value = lexico.finishedGames.list().sortedByDescending { it.finishedAt }.map(::finishedItem).map { HistoryItem(it.key, it.title, it.detail, it.score, it.won) }
  }
  ProvidePhotos(online, lobby) {
    SectionFrame(HomeTab.GAMES, nav::back, { openTab(nav, it) }) {
      GamesSection(onlineGames(lobby) + bots, history, { id -> openGame(id, saved, client, lobby, nav) }) { nav.go(Screen.Review(it)) }
    }
  }
}

private fun openGame(id: String, saved: List<app.lexico.game.storage.SavedGame>, client: OnlineClient, lobby: Lobby, nav: Navigator) {
  saved.find { it.id == id }?.let { nav.go(Screen.Continue(it)); return }
  openOnlineGame(client, lobby, id, nav)
}

internal fun onlineGames(lobby: Lobby): List<OngoingGame> {
  val adjourned = lobby.adjourned.map(::adjournedItem).filter { it.pending && (!it.duplicate || it.available) }.map(::ongoingOf)
  val live = lobby.live.filter { it.result.isEmpty() }.map { ongoingOf(liveItem(it)) }
  return ongoingOrder(live + adjourned)
}

private fun botGame(lexico: Lexico, saved: app.lexico.game.storage.SavedGame): OngoingGame? {
  val progress = lexico.savedGames.progress(saved) ?: return null
  val item = inProgressItem(saved, progress)
  val name = progress.opponent ?: return null
  if (progress.host != null) return null
  return OngoingGame(saved.id, item.title, "", progress.myScore, progress.opponentScore, true, "🤖 Contra bot", face = { BotPhoto(name, it) })
}

@Composable
internal fun MinigamesRoute(nav: Navigator) {
  SectionFrame(HomeTab.MINIGAMES, nav::back, { openTab(nav, it) }) {
    MinigamesSection(minigames(nav))
  }
}

private fun minigames(nav: Navigator): List<MinigameItem> = listOf(
  MinigameItem("Scrabble Sprint", "S", 1) { nav.go(Screen.NewSprint) },
  MinigameItem("Finales", "F", 4) { nav.go(Screen.NewEndgame) },
  MinigameItem("¿Cuántas recuerdas?", "R", 1) { nav.go(Screen.NewRecall) },
  MinigameItem("Anagrama", "A", 1) { nav.go(Screen.NewAnagram) },
  MinigameItem("PoliDupli", "D", 2) { nav.go(Screen.NewPoliDuplicate) },
)

@Composable
internal fun PeopleRoute(lexico: Lexico, nav: Navigator) {
  val online = rememberOnline()
  val client = rememberClient(lexico)
  val lobby by client.lobby.collectAsState()
  val session by online.account.session.collectAsState()
  var query by remember { mutableStateOf("") }
  val ranking by produceState<Result<List<app.lexico.ui.common.RankItem>>?>(null, query) {
    delay(if (query.isEmpty()) 0 else 300)
    value = online.api.ranking(query.trim())
  }
  val composer = remember { Composer() }
  val profiles = remember { ProfileContext(client, composer, nav::go) }
  ProvidePhotos(online, lobby) {
    ProfileHost(online, profiles) {
      val opener = LocalProfileOpener.current
      SectionFrame(HomeTab.PEOPLE, nav::back, { openTab(nav, it) }, extra = { RecordsButton(nav::go) }) {
        PeopleSection(ranking?.getOrNull(), ranking?.exceptionOrNull()?.message, query, { query = it }, session?.name.orEmpty()) { r ->
          opener?.open(r.name, r.country)
        }
      }
      ComposerDialogs(client, contacts(lobby, emptyList(), emptyList()), null, composer)
    }
  }
}
