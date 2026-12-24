package app.lexico.mock

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.lexico.model.Board
import app.lexico.ui.board.BoardStyles
import app.lexico.ui.board.ScrabbleBoard
import kotlinx.coroutines.delay

@Composable
fun DemoBoard(modifier: Modifier = Modifier) {
  var board by remember { mutableStateOf(Board.EMPTY) }
  LaunchedEffect(Unit) { while (true) replay { board = it } }
  Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    ScrabbleBoard(board, Modifier.aspectRatio(1f, matchHeightConstraintsFirst = true), BoardStyles.Polimita)
  }
}

private suspend fun replay(show: (Board) -> Unit) {
  var board = Board.EMPTY
  show(board)
  for (placement in SAMPLE_GAME) {
    delay(PAUSE_MS)
    board = runCatching { board.play(placement) }.getOrDefault(board)
    show(board)
  }
  delay(FINAL_PAUSE_MS)
}

private val SAMPLE_GAME = listOf(
  "h4 SAETANDO", "4h .OLA", "k1 CAZ.", "11e PAL.S", "e11 .ERA", "14a JUEG.", "9h .ABO",
)

private const val PAUSE_MS = 1600L

private const val FINAL_PAUSE_MS = 6000L
