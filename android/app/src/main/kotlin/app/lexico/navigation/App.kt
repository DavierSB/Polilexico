package app.lexico.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import app.lexico.game.Lexico
import app.lexico.menu.AboutDialog
import app.lexico.menu.COMMUNITY_URL
import app.lexico.menu.ContactDialog
import app.lexico.menu.MenuState
import app.lexico.menu.OptionsDialog
import app.lexico.menu.Settings
import app.lexico.menu.SideMenu
import app.lexico.menu.ThemeState
import app.lexico.menu.rememberMenuState
import app.lexico.modes.lists.WordLexicon
import app.lexico.modes.scoring.engineScorer
import app.lexico.game.Cue
import app.lexico.sound.CuePlayer
import app.lexico.sound.LocalCues
import app.lexico.ui.board.LocalPlayScorer
import app.lexico.ui.board.ThemeDialog
import app.lexico.ui.board.Themed
import app.lexico.ui.classic.LocalShowUnseen
import app.lexico.ui.common.LocalConfettiStart
import app.lexico.ui.common.LocalHomeButton
import app.lexico.ui.common.LocalOnlineChip
import app.lexico.home.BarChip
import app.lexico.update.UpdateCard
import app.lexico.update.Updates
import kotlinx.coroutines.launch

@Composable
fun App(lexico: Lexico, settings: Settings, updates: Updates, version: String) {
  val cues = rememberCuePlayer(settings)
  val nav = remember(cues) { Navigator(cues::click) }
  val engine = rememberCreated(lexico) { lexico.start() }
  val menu = rememberMenuState()
  val themes = remember { ThemeState(settings) }
  BackHandler(enabled = nav.canGoBack, onBack = nav::back)
  ReturnToOnlineGame(nav)
  LaunchedEffect(updates) { updates.check() }
  LaunchedEffect(updates) { updates.watch() }
  Themed(themes.current) {
    Surface(Modifier.fillMaxSize()) {
      Box(Modifier.fillMaxSize()) {
        Drawer(nav, menu, { AppMenu(nav, menu, themes, updates, cues::click) }) {
          ScreenFrame(nav.current) { Screens(engine, lexico, nav, settings, themes, menu, cues, updates.available != null) }
        }
        IncomingInvites(nav, settings.noChallenges, Modifier.align(Alignment.TopCenter).safeDrawingPadding().padding(12.dp))
        UpdateOffer(nav, updates, cues::click, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(12.dp))
        RemoteAsks(nav, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = 88.dp))
        if (engine?.isSuccess == true) TourAnnouncement(nav)
      }
      Dialogs(settings, themes, menu, version)
    }
  }
}

@Composable
private fun UpdateOffer(nav: Navigator, updates: Updates, click: () -> Unit, modifier: Modifier) {
  val scope = rememberCoroutineScope()
  val release = updates.offer?.takeIf { !nav.current.isGame } ?: return
  UpdateCard(release.version, updates.progress, { click(); scope.launch { updates.install() } }, { click(); updates.dismiss() }, modifier)
}

@Composable
private fun Drawer(nav: Navigator, menu: MenuState, drawer: @Composable () -> Unit, content: @Composable () -> Unit) {
  ModalNavigationDrawer(
    drawerState = menu.drawer,
    gesturesEnabled = !nav.current.isGame || menu.drawer.isOpen,
    drawerContent = drawer,
    content = content,
  )
}

@Composable
private fun Dialogs(settings: Settings, themes: ThemeState, menu: MenuState, version: String) {
  if (menu.showOptions) OptionsDialog(settings) { menu.showOptions = false }
  if (menu.showContact) ContactDialog(version) { menu.showContact = false }
  if (menu.showAbout) AboutDialog(version) { menu.showAbout = false }
  if (themes.picking) ThemeDialog(themes.current, themes.look, themes::choose, themes::chooseLook) { themes.picking = false }
}

@Composable
private fun Screens(
  engine: Result<Unit>?, lexico: Lexico, nav: Navigator, settings: Settings, themes: ThemeState, menu: MenuState, cues: CuePlayer,
  hasUpdate: Boolean,
) {
  val scorer = remember(lexico) { engineScorer(lexico) }
  LaunchedEffect(engine) { if (engine?.isSuccess == true) runCatching { WordLexicon.warmInBackground(lexico) } }
  WhenReady(engine, "Cargando el motor…") {
    StayOnline(lexico, settings.hidden)
    CompositionLocalProvider(
      LocalPlayScorer provides scorer.takeIf { settings.liveScore },
      LocalShowUnseen provides settings.showUnseen,
      LocalCues provides cues::play,
      LocalConfettiStart provides { cues.play(Cue.CELEBRATION) },
      LocalHomeButton provides rememberHomeButton(nav, lexico),
      LocalOnlineChip provides rememberBarChip(nav),
    ) {
      WordLookupHost(lexico, cues::click) { Content(nav.current, lexico, nav, settings, themes, hasUpdate, onMenu = menu::open) }
    }
  }
}

@Composable
private fun rememberHomeButton(nav: Navigator, lexico: Lexico): (@Composable () -> Unit)? {
  val session by rememberOnline().account.session.collectAsState()
  val profile = session?.takeIf { nav.current.showsProfile }
  return remember(nav, profile) {
    profile?.let { p -> { AccountButtons(p, lexico, records = nav.current is Screen.Play, onGame = nav::go) { nav.go(Screen.OnlineProfile) } } }
  }
}

@Composable
private fun rememberBarChip(nav: Navigator): @Composable (compact: Boolean) -> Unit =
  remember(nav) { { compact -> BarChip(compact, nav::go) } }

@Composable
private fun rememberCuePlayer(settings: Settings): CuePlayer {
  val ctx = LocalContext.current.applicationContext
  return remember(settings) { CuePlayer(ctx, settings) }
}

@Composable
private fun AppMenu(nav: Navigator, menu: MenuState, themes: ThemeState, updates: Updates, click: () -> Unit) {
  val scope = rememberCoroutineScope()
  val uri = LocalUriHandler.current
  LaunchedEffect(menu.drawer.isOpen) { if (menu.drawer.isOpen) updates.refresh() }
  SideMenu(
    atHome = nav.current == Screen.Home,
    hasUpdate = updates.available != null,
    progress = updates.progress,
    onHome = { nav.home(); menu.close() },
    onStats = { nav.go(Screen.Stats); menu.close() },
    onTheme = { click(); themes.picking = true; menu.close() },
    onOptions = { click(); menu.showOptions = true; menu.close() },
    onCommunity = { click(); uri.openUri(COMMUNITY_URL); menu.close() },
    onContact = { click(); menu.showContact = true; menu.close() },
    onAbout = { click(); menu.showAbout = true; menu.close() },
    onUpdate = { click(); scope.launch { updates.install() } },
  )
}

@Composable
private fun ScreenFrame(screen: Screen, content: @Composable () -> Unit) {
  val margin = if (screen.hasBoard) 2.dp else 12.dp
  Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(horizontal = margin, vertical = 6.dp)) { content() }
}
