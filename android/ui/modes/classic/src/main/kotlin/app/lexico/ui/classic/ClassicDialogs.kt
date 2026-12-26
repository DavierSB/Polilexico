package app.lexico.ui.classic

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import app.lexico.ui.board.BoardStyle
import app.lexico.ui.board.TilePlacer
import app.lexico.ui.common.BagDialog
import app.lexico.ui.common.ConfirmDialog
import app.lexico.ui.common.ResignDialog
import kotlinx.coroutines.delay

private const val END_PAUSE_MS = 1500L
private const val LANDING_GAP_MS = 160L
private const val LANDING_DROP_MS = 300L

@Composable
internal fun rememberClassicDialogs(view: ClassicView): ClassicDialogs {
  val dialogs = remember { ClassicDialogs() }
  var wasOver: Boolean? by remember { mutableStateOf(null) }
  val end = view.end
  LaunchedEffect(end != null) {
    val fresh = wasOver == false
    wasOver = end != null
    if (fresh && end != null) {
      delay(endPauseMs(view, end))
      dialogs.announce(end)
    }
  }
  WatchInvalid(view, dialogs)
  WatchPlayed(view, dialogs)
  WatchClaim(view, dialogs)
  return dialogs
}

private fun endPauseMs(view: ClassicView, end: GameEnd): Long =
  if (end.ending == null) 0 else END_PAUSE_MS + landingMs(view)

private fun landingMs(view: ClassicView): Long {
  val tiles = view.board.latest.size
  if (tiles == 0 || view.moves.lastOrNull()?.side != Side.OPPONENT) return 0
  return (tiles - 1) * LANDING_GAP_MS + LANDING_DROP_MS
}

@Composable
private fun WatchClaim(view: ClassicView, dialogs: ClassicDialogs) {
  var seen by remember { mutableStateOf<Int?>(null) }
  val claim = view.claim
  LaunchedEffect(claim?.seq) {
    if (seen != null && claim != null && claim.seq != seen && !view.watching) dialogs.claim = claim
    seen = claim?.seq ?: 0
  }
}

@Composable
private fun WatchInvalid(view: ClassicView, dialogs: ClassicDialogs) {
  var seen by remember { mutableIntStateOf(-1) }
  val moves = view.moves
  LaunchedEffect(moves.size) {
    if (seen >= 0 && !view.watching) moves.drop(seen).lastOrNull { it.type == MoveType.INVALID }?.let { dialogs.invalid = it }
    seen = moves.size
  }
}

@Composable
private fun WatchPlayed(view: ClassicView, dialogs: ClassicDialogs) {
  var seen by remember { mutableIntStateOf(-1) }
  val moves = view.moves
  LaunchedEffect(moves.size) {
    if (seen >= 0 && view.afterMove != null) moves.drop(seen).lastOrNull { it.side == Side.ME }?.let { dialogs.played = it.takeIf { m -> m.type != MoveType.INVALID } }
    seen = moves.size
  }
}

@Stable
internal class ClassicDialogs {
  var moves by mutableStateOf(false)
  var bag by mutableStateOf(false)
  var pass by mutableStateOf(false)
  var resign by mutableStateOf(false)
  var invalid by mutableStateOf<Move?>(null)
  var played by mutableStateOf<Move?>(null)
  var claim by mutableStateOf<ClaimVerdict?>(null)
  var ending by mutableStateOf(false)
  var result by mutableStateOf(false)

  fun announce(end: GameEnd) {
    if (end.ending != null) ending = true else result = true
  }

  fun closeEnding() {
    ending = false
    result = true
  }
}

@Composable
internal fun ClassicDialogsShown(view: ClassicView, c: TilePlacer, actions: ClassicActions, dialogs: ClassicDialogs, style: BoardStyle) {
  val end = view.end
  if (dialogs.ending && end?.ending != null) EndingDialog(view, end.ending, dialogs::closeEnding)
  if (dialogs.result && end != null) ResultPopup(view, end, actions) { dialogs.result = false }
  if (dialogs.moves) MovesDialog(view) { dialogs.moves = false }
  if (dialogs.bag) UnseenDialog(view) { dialogs.bag = false }
  if (dialogs.pass) PassDialog(c, actions, dialogs, view.finalPass)
  BagOutShown(view, c, actions)
  if (dialogs.resign) ResignDialog(onResign = actions::resign, onContinue = { dialogs.resign = false })
  dialogs.invalid?.let { InvalidMoveDialog(it, style) { dialogs.invalid = null } }
  PlayedShown(view, dialogs)
  dialogs.claim?.let { ClaimDialog(it, view.opponent) { dialogs.claim = null } }
}

@Composable
private fun PlayedShown(view: ClassicView, dialogs: ClassicDialogs) {
  val after = view.afterMove?.takeIf { view.end == null } ?: return
  dialogs.played?.let { PlayedDialog(it, after.next) { dialogs.played = null } }
}

@Composable
private fun UnseenDialog(view: ClassicView, close: () -> Unit) {
  BagDialog(view.bag, view.unseen.size - view.bag, view.unseen.takeIf { LocalShowUnseen.current }, close)
}

@Composable
private fun PassDialog(c: TilePlacer, actions: ClassicActions, dialogs: ClassicDialogs, finalPass: Boolean) {
  ConfirmDialog(
    if (finalPass) "¿Aceptar la jugada y terminar?" else "¿Pasar el turno?", yes = if (finalPass) "Aceptar" else "Pasar", no = "No",
    onYes = { dialogs.pass = false; c.recall(); actions.pass() },
    onNo = { dialogs.pass = false },
  )
}
