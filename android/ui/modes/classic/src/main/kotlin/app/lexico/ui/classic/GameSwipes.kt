package app.lexico.ui.classic

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.unit.dp
import app.lexico.ui.board.SmallButton
import kotlin.math.abs

private val MIN_SWIPE = 72.dp
private const val FLATNESS = 1.5f

class GameSwipe(val previous: () -> Unit, val next: () -> Unit)

@Composable
internal fun GameSwipes(swipe: GameSwipe?, content: @Composable () -> Unit) {
  val latest by rememberUpdatedState(swipe)
  val gesture = if (swipe == null) Modifier else Modifier.pointerInput(Unit) { detectSwipes { latest?.follow(it) } }
  Box(Modifier.fillMaxSize().then(gesture)) { content() }
}

@Composable
internal fun SwipeButtons(swipe: GameSwipe) {
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    SmallButton("‹ Anterior", onClick = swipe.previous)
    SmallButton("Siguiente ›", onClick = swipe.next)
  }
}

private fun GameSwipe.follow(leftwards: Boolean) = if (leftwards) next() else previous()

private suspend fun PointerInputScope.detectSwipes(onSwipe: (leftwards: Boolean) -> Unit) {
  var moved = Offset.Zero
  detectHorizontalDragGestures(
    onDragStart = { moved = Offset.Zero },
    onDragEnd = { if (isSwipe(moved, MIN_SWIPE.toPx())) onSwipe(moved.x < 0) },
  ) { change, _ ->
    moved += change.positionChange()
    change.consume()
  }
}

private fun isSwipe(moved: Offset, min: Float): Boolean = abs(moved.x) >= min && abs(moved.x) >= abs(moved.y) * FLATNESS
