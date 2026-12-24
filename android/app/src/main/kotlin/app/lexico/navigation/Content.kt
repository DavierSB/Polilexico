package app.lexico.navigation

import app.lexico.ui.common.LocalHomeButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.lexico.game.Lexico
import app.lexico.game.race.RaceGame
import app.lexico.game.storage.Mode
import app.lexico.home.HomeScreen
import app.lexico.ui.common.HomeTab
import app.lexico.games.folderOf
import app.lexico.home.MenuCounts
import app.lexico.ui.common.SavedShortcuts
import app.lexico.menu.Settings
import app.lexico.menu.ThemeState
import app.lexico.modes.analysis.engineAnagrams
import app.lexico.modes.analysis.engineAnalyst
import app.lexico.modes.anagram.toRace
import app.lexico.modes.anagram.toSetup
import app.lexico.modes.duplicate.toSetup
import app.lexico.modes.recall.toRace
import app.lexico.modes.recall.toSetup
import app.lexico.modes.sprint.toRace
import app.lexico.modes.sprint.toSetup
import app.lexico.ui.anagram.NewAnagramScreen
import app.lexico.ui.analysis.AnagrammerScreen
import app.lexico.ui.analysis.AnalyzerScreen
import app.lexico.ui.classic.NewEndgameScreen
import app.lexico.ui.recall.NewRecallScreen
import app.lexico.ui.polidup.NewPoliDuplicateScreen
import app.lexico.ui.sprint.NewSprintScreen

@Composable
internal fun Content(
  screen: Screen, lexico: Lexico, nav: Navigator, settings: Settings, themes: ThemeState, hasUpdate: Boolean, onMenu: () -> Unit,
) {
  if (screen.isGame) GameScreens(screen, lexico, nav, themes) else OtherScreens(screen, lexico, nav, settings, themes, hasUpdate, onMenu)
}

@Composable
private fun GameScreens(screen: Screen, lexico: Lexico, nav: Navigator, themes: ThemeState) {
  when (screen) {
    is Screen.Classic -> ClassicRoute(screen, lexico, nav, themes)
    is Screen.WifiHost -> WifiHostRoute(screen, lexico, nav, themes)
    is Screen.WifiJoin -> WifiJoinRoute(screen, lexico, nav, themes)
    is Screen.DuplicateWifiHost -> DuplicateHostRoute(screen, nav, themes)
    is Screen.DuplicateWifiJoin -> DuplicateJoinRoute(screen, nav, themes)
    is Screen.Endgame -> EndgameRoute(screen, lexico, nav, themes)
    is Screen.EndgameRetry -> EndgameRetryRoute(screen, lexico, nav, themes)
    is Screen.EndgameReplay -> EndgameReplayRoute(screen, lexico, nav, themes)
    is Screen.EndgameWifiHost -> EndgameHostRoute(screen, lexico, nav, themes)
    is Screen.EndgameWifiJoin -> EndgameJoinRoute(screen, lexico, nav, themes)
    is Screen.RaceHost -> RaceHostRoute(screen, lexico, nav, themes)
    is Screen.RaceJoin -> RaceJoinRoute(screen, lexico, nav, themes)
    is Screen.Duplicate -> DuplicateRoute(screen, lexico, nav, themes)
    is Screen.Recall -> RecallRoute(screen, lexico, nav, themes)
    is Screen.Sprint -> SprintRoute(screen, lexico, nav, themes)
    is Screen.Anagram -> AnagramRoute(screen, lexico, nav, themes)
    is Screen.PoliDuplicate -> PoliDuplicateRoute(screen, lexico, nav, themes)
    is Screen.TourGame -> TourGameRoute(screen, lexico, nav, themes)
    is Screen.Continue -> ContinueRoute(screen, lexico, nav, themes)
    Screen.OnlinePlay -> OnlinePlayRoute(lexico, nav, themes)
    else -> Unit
  }
}

@Composable
private fun OtherScreens(
  screen: Screen, lexico: Lexico, nav: Navigator, settings: Settings, themes: ThemeState, hasUpdate: Boolean, onMenu: () -> Unit,
) {
  val style = settings.theme.board(settings.boardLook)
  when (screen) {
    Screen.Minigames -> MinigamesRoute(nav)
    Screen.People -> PeopleRoute(lexico, nav)
    Screen.Tournaments -> TournamentsRoute(nav)
    is Screen.Tournament -> TournamentRoute(screen, lexico, nav)
    Screen.Games -> GamesRoute(lexico, nav)
    Screen.Home, Screen.Study, Screen.Lists ->
      HomeScreen(screen, style, rememberCounts(screen, lexico), lexico.demoGames::nextPlacements, hasUpdate, onMenu, nav::back, nav::go) { openTab(nav, it) }
    is Screen.Play -> PlayRoute(screen.mode, lexico, settings, nav)
    Screen.NewEndgame -> NewEndgameScreen(
      rememberSaved(Mode.ENDGAME, lexico, nav), nav::back, onStart = { nav.replace(Screen.Endgame(it)) }, onHost = { config, name -> nav.replace(Screen.EndgameWifiHost(config, name)) },
    ) { nav.replace(Screen.EndgameWifiJoin(it)) }
    Screen.NewRecall -> NewRecallScreen(
      nav::back, { lexico.recallRecords.best(it.toSetup()) }, onStart = { nav.replace(Screen.Recall(it)) },
      onHost = { nav.replace(Screen.RaceHost(it.toRace(), it.name)) },
    ) { nav.replace(Screen.RaceJoin(RaceGame.RECALL, it)) }
    Screen.NewAnagram -> NewAnagramScreen(
      nav::back, { lexico.anagramRecords.best(it.toSetup()) }, onStart = { nav.replace(Screen.Anagram(it)) },
      onHost = { nav.replace(Screen.RaceHost(it.toRace(), it.name)) },
    ) { nav.replace(Screen.RaceJoin(RaceGame.ANAGRAM, it)) }
    Screen.NewSprint -> NewSprintScreen(
      nav::back, { lexico.sprintRecords.best(it.toSetup()) }, onStart = { nav.replace(Screen.Sprint(it)) },
      onHost = { nav.replace(Screen.RaceHost(it.toRace(), it.name)) },
    ) { nav.replace(Screen.RaceJoin(RaceGame.SPRINT, it)) }
    Screen.NewPoliDuplicate -> NewPoliDuplicateScreen(
      nav::back, { lexico.poliDuplicateRecords.best(it.toSetup()) }, onStart = { nav.replace(Screen.PoliDuplicate(it)) },
    )
    is Screen.Analyzer -> AnalyzerScreen(style, remember(lexico) { engineAnalyst(lexico) }, nav::back, screen.editor) { nav.go(Screen.PositionReview(it)) }
    is Screen.PositionReview -> PositionReviewRoute(screen, lexico, nav, themes)
    Screen.Anagrammer -> AnagrammerScreen(style, remember(lexico) { engineAnagrams(lexico) }, nav::back)
    Screen.NewList -> NewListRoute(lexico, nav)
    Screen.WordLists -> WordListsRoute(lexico, nav)
    Screen.UnfinishedStudies -> UnfinishedStudiesRoute(lexico, nav)
    Screen.CompletedStudies -> CompletedStudiesRoute(lexico, nav)
    is Screen.ListFolder -> ListFolderRoute(screen, lexico, nav)
    is Screen.WordListDetail -> WordListDetailRoute(screen, lexico, nav)
    is Screen.ListStudy -> ListStudyRoute(screen, lexico, nav)
    is Screen.ListTest -> ListTestRoute(screen, lexico, nav, themes)
    Screen.WordSearch -> WithBottomTabs(HomeTab.DICTIONARY, nav) { CompositionLocalProvider(LocalHomeButton provides null) { WordSearchRoute(lexico, nav) } }
    is Screen.InProgress -> InProgressRoute(screen, lexico, nav)
    is Screen.FinishedFolder -> FinishedFolderRoute(screen, lexico, nav)
    is Screen.Review -> ReviewRoute(screen, lexico, nav, themes)
    is Screen.RecordReview -> RecordReviewRoute(screen, lexico, nav, themes)
    Screen.Stats -> StatsRoute(lexico, settings, nav)
    Screen.OnlineAccount -> OnlineAccountRoute(nav)
    Screen.OnlineLogIn -> OnlineAccountRoute(nav, existing = true)
    is Screen.OnlineNewClassic -> NewOnlineClassicRoute(screen, lexico, nav)
    Screen.OnlineNewDuplicate -> NewOnlineDuplicateRoute(lexico, nav)
    Screen.OnlineProfile -> OnlineProfileRoute(nav)
    else -> Unit
  }
}

@Composable
private fun rememberCounts(menu: Screen, lexico: Lexico): MenuCounts =
  remember(menu) { MenuCounts(if (menu == Screen.Lists) unfinishedStudies(lexico) else 0) }

@Composable
internal fun rememberSaved(mode: Mode, lexico: Lexico, nav: Navigator): SavedShortcuts {
  val count = remember(mode) { lexico.savedGames.list().count { it.mode == mode } }
  return SavedShortcuts(count, { nav.go(Screen.InProgress(mode)) }) { nav.go(Screen.FinishedFolder(folderOf(mode))) }
}
