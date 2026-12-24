package app.lexico.soundboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import app.lexico.model.Board
import app.lexico.sounds.SoundPlayer
import app.lexico.ui.board.BoardStyles
import app.lexico.ui.classic.ClassicActions
import app.lexico.ui.classic.ClassicSamples
import app.lexico.ui.classic.ClassicScreen
import app.lexico.ui.classic.ClassicView
import app.lexico.ui.classic.Side
import app.lexico.ui.common.LexicoTheme
import kotlinx.coroutines.delay

private const val THINKING_MS = 10_000L
private const val RIVAL = "Ana"
private const val MOVES_BEFORE = 3

@Composable
fun RivalTrial(file: String, close: () -> Unit) {
  val ctx = LocalContext.current
  val player = remember { SoundPlayer(ctx) }
  var played by remember { mutableStateOf(false) }
  LaunchedEffect(file) {
    delay(THINKING_MS)
    played = true
    rawSound(ctx, file)?.let { player.play(it) }
  }
  BackHandler(onBack = close)
  LexicoTheme {
    Surface(Modifier.fillMaxSize()) {
      Box(Modifier.safeDrawingPadding()) { ClassicScreen(if (played) afterRival else beforeRival, BoardStyles.Night, leaving(close)) }
    }
  }
}

private val beforeRival: ClassicView = ClassicSamples.inProgress.copy(
  opponent = RIVAL, board = Board.of("h8 CASA", "8h .ERO", "k5 LOB."), myScore = 21, opponentScore = 6, turn = Side.OPPONENT,
  moves = ClassicSamples.inProgress.moves.take(MOVES_BEFORE),
)

private val afterRival: ClassicView = beforeRival.copy(
  board = Board.of("h8 CASA", "8h .ERO", "k5 LOB.", "5k .UNA"), opponentScore = 14, turn = Side.ME,
  moves = ClassicSamples.inProgress.moves.take(MOVES_BEFORE + 1),
)

private fun leaving(close: () -> Unit): ClassicActions = object : ClassicActions by ClassicSamples.noActions {
  override fun exit() = close()
}
