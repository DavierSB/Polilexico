package app.lexico.ui.lists

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import app.lexico.ui.board.BoardStyle
import app.lexico.ui.board.RackTile

private val LIFT = 40.dp

internal sealed interface Spot {
  data class Slot(val index: Int) : Spot
  data class Pool(val index: Int) : Spot
  data object Tray : Spot
}

internal class Lifted(val from: Spot, val letter: String, val size: Dp)

@Stable
internal class TileDrag(private val onDrop: (Spot, Spot?) -> Unit) {
  var lifted: Lifted? by mutableStateOf(null)
    private set
  private var point by mutableStateOf(Offset.Zero)
  var area: LayoutCoordinates? = null
  private val spots = mutableMapOf<Spot, LayoutCoordinates>()

  fun track(spot: Spot, at: LayoutCoordinates) {
    spots[spot] = at
  }

  fun start(tile: Lifted, at: Offset, lift: Float) {
    val origin = spots[tile.from]?.takeIf { it.isAttached } ?: return
    lifted = tile
    point = origin.localToWindow(at) - Offset(0f, lift)
  }

  fun moveBy(amount: Offset) {
    point += amount
  }

  fun drop() {
    val from = lifted?.from ?: return
    val to = target()
    lifted = null
    onDrop(from, to)
  }

  fun cancel() {
    lifted = null
  }

  fun localPoint(): Offset = area?.takeIf { it.isAttached }?.windowToLocal(point) ?: Offset.Zero

  private fun target(): Spot? = spots.entries.sortedBy { it.key == Spot.Tray }
    .firstOrNull { (_, at) -> at.isAttached && at.boundsInWindow().contains(point) }?.key
}

internal fun Modifier.dropSpot(drag: TileDrag, spot: Spot): Modifier = onGloballyPositioned { drag.track(spot, it) }

internal fun Modifier.dragSpot(drag: TileDrag, spot: Spot, letter: String?, size: Dp): Modifier {
  val tracked = dropSpot(drag, spot)
  if (letter == null) return tracked
  val tile = Lifted(spot, letter, size)
  return tracked.pointerInput(drag, spot, letter, size) {
    detectDragGestures(
      onDragStart = { at -> drag.start(tile, at, LIFT.toPx()) },
      onDragEnd = drag::drop,
      onDragCancel = drag::cancel,
    ) { change, amount ->
      change.consume()
      drag.moveBy(amount)
    }
  }
}

@Composable
internal fun LiftedTile(drag: TileDrag, style: BoardStyle) {
  val tile = drag.lifted ?: return
  Box(Modifier.offset { drag.localPoint().round() - IntOffset(tile.size.roundToPx() / 2, tile.size.roundToPx() / 2) }) {
    RackTile(tile.letter, style, tile.size, marked = true)
  }
}
