package app.lexico.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lexico.online.OnlineClient
import app.lexico.ui.common.NameFlag
import app.lexico.ui.common.PersonAvatar

@Composable
internal fun InvolvedGate(client: OnlineClient, nav: Navigator, content: @Composable () -> Unit) {
  val room by client.room.collectAsState()
  val lobby by client.lobby.collectAsState()
  content()
  val seated = room?.takeIf { client.seatedInTimedGame() }
  val live = lobby.live.firstOrNull { it.result.isEmpty() }
  when {
    seated != null -> InvolvedDialog(nav, Opponent(plainName(rivalOf(seated)), lobby.people.find { it.name == plainName(rivalOf(seated)) }?.country.orEmpty(), currentScore(client))) { nav.replace(Screen.OnlinePlay) }
    live != null -> InvolvedDialog(nav, Opponent(live.opponent, live.country, "${live.myScore} – ${live.rivalScore}")) { client.reopen(live.id); nav.replace(Screen.OnlinePlay) }
  }
}

private class Opponent(val name: String, val country: String, val score: String?)

@Composable
private fun currentScore(client: OnlineClient): String? {
  val state = client.game.collectAsState().value?.state?.collectAsState()?.value ?: return null
  return "${state.myScore} – ${state.opponentScore}"
}

@Composable
private fun InvolvedDialog(nav: Navigator, rival: Opponent, onContinue: () -> Unit) {
  AlertDialog(
    onDismissRequest = nav::back,
    text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(INVOLVED); Versus(rival) } },
    confirmButton = { TextButton(onClick = onContinue) { Text("Continuar partida") } },
    dismissButton = { TextButton(onClick = nav::back) { Text("Cerrar") } },
  )
}

@Composable
private fun Versus(rival: Opponent) {
  Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    PersonAvatar(rival.name, rival.country, size = 36.dp)
    NameFlag(rival.name, rival.country, Modifier.weight(1f))
    rival.score?.let { Text(it, fontSize = 18.sp, fontWeight = FontWeight.Black) }
  }
}

private const val INVOLVED = "Termina la partida en la que estás involucrado primero."
