package app.lexico.navigation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lexico.game.Lexico
import app.lexico.game.storage.Mode
import app.lexico.home.rememberPresence
import app.lexico.menu.Settings
import app.lexico.modes.duplicate.toSetup
import app.lexico.ui.classic.NewClassicScreen
import app.lexico.ui.common.Header
import app.lexico.ui.common.LocalShowLocalTab
import app.lexico.ui.common.NoProfileCard
import app.lexico.ui.common.onlineLabel
import app.lexico.ui.duplicate.NewDuplicateScreen

private val chosenOnline = mutableMapOf<Mode, Boolean>()

internal fun preferOnline(mode: Mode) {
  chosenOnline[mode] = true
}

@Composable
internal fun PlayRoute(mode: Mode, lexico: Lexico, settings: Settings, nav: Navigator) {
  val client = rememberClient(lexico)
  var online by remember(mode) { mutableStateOf(chosenOnline[mode] == true || client.hasOwnGame(mode == Mode.DUPLICATE)) }
  val choose = { remote: Boolean -> online = remote; chosenOnline[mode] = remote }
  val top = @Composable { PlayTop(mode, online, nav::back, choose) }
  when {
    online -> OnlinePlayTab(mode, top, lexico, settings, nav) { choose(false) }
    mode == Mode.DUPLICATE -> LocalDuplicate(top, lexico, nav)
    else -> LocalClassic(top, lexico, nav)
  }
}

@Composable
private fun OnlinePlayTab(mode: Mode, top: @Composable () -> Unit, lexico: Lexico, settings: Settings, nav: Navigator, toLocal: () -> Unit) {
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    top()
    CompositionLocalProvider(LocalShowLocalTab provides toLocal) { OnlineLobbyRoute(mode, lexico, settings, nav) }
  }
}

@Composable
private fun OnlineLobbyRoute(mode: Mode, lexico: Lexico, settings: Settings, nav: Navigator) {
  val online = rememberOnline()
  val session by online.account.session.collectAsState()
  val current = session ?: return NoProfileCard(rememberPresence()) { nav.go(Screen.OnlineAccount) }
  OnlinePanelHost(current, mode, online, lexico, settings, nav)
}

@Composable
private fun LocalClassic(top: @Composable () -> Unit, lexico: Lexico, nav: Navigator) {
  NewClassicScreen(
    top, rememberSaved(Mode.CLASSIC, lexico, nav), onStart = { nav.replace(Screen.Classic(it)) },
    onHost = { config, name -> nav.replace(Screen.WifiHost(config, name)) },
  ) { nav.replace(Screen.WifiJoin(it)) }
}

@Composable
private fun LocalDuplicate(top: @Composable () -> Unit, lexico: Lexico, nav: Navigator) {
  NewDuplicateScreen(
    top, rememberSaved(Mode.DUPLICATE, lexico, nav), { lexico.duplicateRecords.best(it.toSetup()) },
    onStart = { nav.replace(Screen.Duplicate(it)) }, onHost = { nav.replace(Screen.DuplicateWifiHost(it)) },
  ) { nav.replace(Screen.DuplicateWifiJoin(it)) }
}

@Composable
private fun PlayTop(mode: Mode, online: Boolean, back: () -> Unit, choose: (Boolean) -> Unit) {
  Header(if (mode == Mode.DUPLICATE) "Duplicada" else "Clásica", back)
  PrimaryTabRow(selectedTabIndex = if (online) 1 else 0) {
    Tab(selected = !online, onClick = { choose(false) }, text = { Text("Local", maxLines = 1) })
    Tab(selected = online, onClick = { choose(true) }, text = { Text(onlineLabel(rememberPresence()), maxLines = 1) })
  }
}
