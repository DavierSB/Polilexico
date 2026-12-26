package app.lexico.ui.classic

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

@Composable
internal fun PlayedDialog(move: Move, next: (() -> Unit)?, close: () -> Unit) {
  Dialog(onDismissRequest = close) {
    Surface(Modifier.widthIn(max = 420.dp), shape = RoundedCornerShape(28.dp), tonalElevation = 6.dp) {
      Column(Modifier.fillMaxWidth().padding(24.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        PlayedLines(move)
        next?.let { Button(onClick = { close(); it() }, Modifier.fillMaxWidth()) { Text("Ir a la siguiente partida") } }
        TextButton(onClick = close, Modifier.align(Alignment.End)) { Text("Cerrar") }
      }
    }
  }
}

@Composable
private fun PlayedLines(move: Move) {
  val (title, detail) = playedText(move)
  Text(title, fontSize = 18.sp, textAlign = TextAlign.Center)
  Text(detail, fontSize = 26.sp, lineHeight = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
}

private fun playedText(move: Move): Pair<String, String> = when (move.type) {
  MoveType.PASS -> "Pasaste" to "0 ptos"
  MoveType.EXCHANGE -> "Cambiaste" to "${move.tiles} ${if (move.tiles == 1) "ficha" else "fichas"}"
  else -> "Jugaste" to "${move.text} ${move.points} ptos"
}
