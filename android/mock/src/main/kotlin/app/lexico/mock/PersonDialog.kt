package app.lexico.mock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lexico.ui.common.NameFlag
import app.lexico.ui.common.PersonAvatar
import app.lexico.ui.common.PersonItem

@Composable
fun PersonDialog(p: PersonItem, pending: (String) -> Unit, close: () -> Unit) {
  val act: (String) -> Unit = { pending(it); close() }
  AlertDialog(
    onDismissRequest = close,
    title = { PersonTitle(p) },
    text = { Text(statusOf(p), color = MaterialTheme.colorScheme.onSurfaceVariant) },
    confirmButton = { PersonActions(p, act) },
    dismissButton = { TextButton(onClick = close) { Text("Cerrar") } },
  )
}

@Composable
private fun PersonTitle(p: PersonItem) {
  Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
    PersonAvatar(p.name, p.country, size = 48.dp)
    NameFlag(p.name, p.country)
  }
}

@Composable
private fun PersonActions(p: PersonItem, act: (String) -> Unit) {
  Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.End) {
    if (watchable(p)) Button(onClick = { act("Ver partida") }) { Text("Ver partida") }
    if (!p.busy) Button(onClick = { act("Retar") }) { Text("Retar") }
    if (p.busy && !watchable(p)) OutlinedButton(onClick = { act("Retar") }) { Text("Retar") }
    OutlinedButton(onClick = { act("Escribir") }) { Text("Escribir") }
  }
}

private fun watchable(p: PersonItem): Boolean = p.busy

private fun statusOf(p: PersonItem): String = when {
  p.game in TIMED_GAMES -> "Jugando una partida con tiempo."
  p.busy -> "Jugando una partida sin tiempo."
  else -> "Disponible"
}

private val TIMED_GAMES = setOf("g1")
