package app.lexico.mock

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lexico.ui.common.LexicoTheme

@Composable
fun MockApp(start: String, variant: String) {
  val context = LocalContext.current
  val pending: (String) -> Unit = { Toast.makeText(context, "$it: por definir", Toast.LENGTH_SHORT).show() }
  var screen by remember { mutableStateOf(startScreen(start)) }
  val go: (String) -> Unit = { if (it in SCREENS) screen = it else pending(it) }
  LexicoTheme {
    if (screen == CLASSIC) ClassicMock(variant, pending, { screen = HOME }, go)
    else SectionScaffold(screen, go) { SectionBody(screen, pending, go) }
  }
  BackHandler(screen != HOME) { screen = HOME }
}

@Composable
private fun SectionScaffold(screen: String, go: (String) -> Unit, content: @Composable () -> Unit) {
  Scaffold(bottomBar = { BottomTabs(screen, go) }) { inner ->
    Column(Modifier.padding(inner).fillMaxSize()) { content() }
  }
}

@Composable
private fun SectionBody(screen: String, pending: (String) -> Unit, go: (String) -> Unit) {
  when (screen) {
    "Torneos" -> TournamentsSection(pending)
    "Partidas" -> GamesSection(pending)
    "Minijuegos" -> MinigamesSection(pending)
    "Personas" -> PeopleSection(pending)
    else -> HomeBody(go)
  }
}

@Composable
private fun HomeBody(open: (String) -> Unit) {
  Column(
    Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 6.dp),
    Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally,
  ) {
    HomeTopBar(open)
    DemoBoard(Modifier.weight(1f, fill = false))
    MENU.forEach { name -> Button(onClick = { open(if (name == "Clásica") CLASSIC else name) }, Modifier.fillMaxWidth()) { Text(name, fontSize = 17.sp) } }
  }
}

private fun startScreen(start: String): String = when (start) {
  "online" -> CLASSIC
  in SCREENS -> start
  else -> HOME
}

const val HOME = "Inicio"

const val CLASSIC = "Clásica"

private val SCREENS = setOf(HOME, CLASSIC, "Torneos", "Partidas", "Minijuegos", "Personas")

private val MENU = listOf("Clásica", "Duplicada", "Estudiar")
