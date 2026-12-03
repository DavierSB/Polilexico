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
import app.lexico.online.RoomInfo
import app.lexico.ui.common.NameFlag
import app.lexico.ui.common.PersonAvatar

@Composable
internal fun InvolvedGate(client: OnlineClient, nav: Navigator, content: @Composable () -> Unit) {
  val room by client.room.collectAsState()
  content()
  room?.takeIf { client.seatedInTimedGame() }?.let { InvolvedDialog(client, it, nav) }
}

@Composable
private fun InvolvedDialog(client: OnlineClient, info: RoomInfo, nav: Navigator) {
  AlertDialog(
    onDismissRequest = nav::back,
    text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(INVOLVED); Versus(client, info) } },
    confirmButton = { TextButton(onClick = { nav.replace(Screen.OnlinePlay) }) { Text("Continuar partida") } },
    dismissButton = { TextButton(onClick = nav::back) { Text("Cerrar") } },
  )
}

@Composable
private fun Versus(client: OnlineClient, info: RoomInfo) {
  val rival = plainName(rivalOf(info))
  val lobby by client.lobby.collectAsState()
  val country = lobby.people.find { it.name == rival }?.country.orEmpty()
  val state = client.game.collectAsState().value?.state?.collectAsState()?.value
  Row(
    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    PersonAvatar(rival, country, size = 36.dp)
    NameFlag(rival, country, Modifier.weight(1f))
    state?.let { Text("${it.myScore} – ${it.opponentScore}", fontSize = 18.sp, fontWeight = FontWeight.Black) }
  }
}

private const val INVOLVED = "Termina la partida en la que estás involucrado primero."
