package app.lexico.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.lexico.game.Lexico
import app.lexico.game.records.FinishedGame
import app.lexico.game.records.GameReview
import app.lexico.game.records.OnlineRecords
import app.lexico.game.records.ReviewTurn
import app.lexico.games.export.GameExport
import app.lexico.game.modes.classic.ClassicGame
import app.lexico.game.modes.duplicate.DuplicateGame
import app.lexico.game.storage.Mode
import app.lexico.games.endgameSession
import app.lexico.games.finishedItem
import app.lexico.games.needsPhotos
import app.lexico.games.folderOf
import app.lexico.games.inProgressItem
import app.lexico.games.preEndgameRanking
import app.lexico.games.reviewView
import app.lexico.games.turnView
import app.lexico.games.StatsGames
import app.lexico.games.statsPage
import app.lexico.games.NO_PROFILE
import app.lexico.online.OnlineApi
import app.lexico.online.OnlineStatsRow
import app.lexico.menu.Settings
import app.lexico.menu.ThemeState
import app.lexico.ui.classic.bot
import app.lexico.ui.games.EndgameSessions
import app.lexico.ui.games.FinishedGamesScreen
import app.lexico.ui.games.GameFolder
import app.lexico.ui.games.InProgressScreen
import app.lexico.ui.games.PreEndgameAnalyses
import app.lexico.ui.games.ReviewScreen
import app.lexico.ui.games.ReviewTurnView
import app.lexico.ui.games.TurnRankings
import app.lexico.ui.games.StatsScreen

@Composable
internal fun InProgressRoute(screen: Screen.InProgress, lexico: Lexico, nav: Navigator) {
  val saves = lexico.savedGames
  val list = { saves.list().filter { it.mode == screen.mode } }
  var games by remember { mutableStateOf(list()) }
  InProgressScreen(
    inProgressTitle(screen.mode), games.map { inProgressItem(it, saves.progress(it)) }, onBack = nav::back,
    onOpen = { id -> games.find { it.id == id }?.let { nav.replace(Screen.Continue(it)) } },
    onDelete = { ids -> games.filter { it.id in ids }.forEach { saves.abandon(it.id, it.mode) }; games = list() },
  )
}

private fun inProgressTitle(mode: Mode): String = when (mode) {
  Mode.CLASSIC -> "Clásicas en curso"
  Mode.DUPLICATE -> "Duplicadas en curso"
  Mode.ENDGAME -> "Finales en curso"
}

@Composable
internal fun ContinueRoute(screen: Screen.Continue, lexico: Lexico, nav: Navigator, themes: ThemeState) {
  WhenReady(rememberCreated(screen) { lexico.continueGame(screen.saved) }, "Abriendo la partida…") { game ->
    when (game) {
      is ClassicGame -> ClassicPlay(game, nav, themes, lexico.finishedGames)
      is DuplicateGame -> DuplicatePlay(game, nav, themes, lexico.duplicateRecords, lexico.finishedGames)
    }
  }
}

@Composable
internal fun FinishedFolderRoute(screen: Screen.FinishedFolder, lexico: Lexico, nav: Navigator) {
  WhenReady(rememberCreated(screen) { lexico.finishedGames.list() }, "Buscando tus partidas…") { all ->
    val games = all.filter { inFolder(it, screen.folder, lexico.onlineRecords) }
    FinishedGamesScreen(screen.folder, games.map(::finishedItem), onBack = nav::back) { path -> nav.go(Screen.Review(path)) }
  }
}

private fun inFolder(g: FinishedGame, folder: GameFolder, online: OnlineRecords): Boolean =
  if (folder == GameFolder.ONLINE) online.contains(g.path) else folderOf(g.mode) == folder && !online.contains(g.path)

@Composable
internal fun StatsRoute(lexico: Lexico, settings: Settings, nav: Navigator) {
  val since = settings.statsSince
  val online = rememberOnlineStats()
  WhenReady(rememberCreated(Screen.Stats) { statsGames(lexico, since) }, "Calculando tus estadísticas…") { games ->
    StatsScreen(pageFor = { statsPage(it, games, online, reset = since > 0) }, onReset = settings::resetStats, onBack = nav::back)
  }
}

@Composable
private fun rememberOnlineStats(): Result<List<OnlineStatsRow>>? {
  val online = rememberOnline()
  val stats by produceState<Result<List<OnlineStatsRow>>?>(null) {
    value = online.account.token()?.let { online.api.stats(it) } ?: Result.failure(Exception(NO_PROFILE))
  }
  return stats
}

private suspend fun statsGames(lexico: Lexico, since: Long): StatsGames = StatsGames(
  lexico.finishedGames.list().filter { it.finishedAt > since },
  lexico.savedGames.abandonedGames().filter { it.at > since },
  lexico.savedGames.unfinished().filter { it.at > since },
)

@Composable
internal fun ReviewRoute(screen: Screen.Review, lexico: Lexico, nav: Navigator, themes: ThemeState) {
  WhenReady(rememberCreated(screen) { lexico.finishedGames.open(screen.path) }, "Abriendo la partida…") { review ->
    GameTheme(review, themes, if (review.game.mode == Mode.DUPLICATE || review.game.host != null) themes.appTheme else bot(review.game.opponent).theme)
    val view = remember(review) { reviewView(review) }
    val sessions: EndgameSessions = remember(view) { { i -> endgameSession(lexico.finishedGames.explore(screen.path, i), view.turns[i], view.opponent, view.me) } }
    val preEndgames: PreEndgameAnalyses = remember(view) {
      { i, update -> preEndgameRanking(lexico.finishedGames.preEndgame(screen.path, i), view.turns[i], update) }
    }
    val rankings = rememberRankings(review) { i -> lexico.finishedGames.ranked(screen.path, i) }
    var exporting by remember { mutableStateOf(false) }
    val replayable by produceState(false, screen.path) { value = review.game.mode == Mode.ENDGAME && lexico.finishedGames.canReplay(screen.path) }
    val onReplay = { nav.replace(Screen.EndgameReplay(screen.path)) }.takeIf { replayable }
    ProvideRecordPhotos(review.game.needsPhotos) {
      ReviewScreen(view, themes.board, sessions, preEndgames, rankings, screen.atEndgame, nav::back, { exporting = true }, onReplay) { themes.picking = true }
    }
    if (exporting) GameExport(screen.path, lexico.finishedGames, themes.board) { exporting = false }
  }
}

@Composable
internal fun RecordReviewRoute(screen: Screen.RecordReview, lexico: Lexico, nav: Navigator, themes: ThemeState) {
  val api = rememberOnline().api
  WhenReady(rememberCreated(screen) { recordPath(screen.game, api, lexico) }, "Abriendo la partida…") { path ->
    ReviewRoute(remember(path) { Screen.Review(path) }, lexico, nav, themes)
  }
}

private suspend fun recordPath(id: Long, api: OnlineApi, lexico: Lexico): String =
  api.recordGame(id).getOrThrow().let { lexico.finishedGames.keepRecordGame(id, it.log, it.gcg) }

@Composable
private fun rememberRankings(review: GameReview, rank: suspend (Int) -> ReviewTurn): TurnRankings = remember(review) {
  val cache = mutableMapOf<Int, ReviewTurnView>()
  val rankings: TurnRankings = { i -> cache.getOrPut(i) { turnView(review, rank(i)) } }
  rankings
}
