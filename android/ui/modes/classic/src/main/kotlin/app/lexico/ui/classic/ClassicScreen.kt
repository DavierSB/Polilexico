package app.lexico.ui.classic

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import app.lexico.ui.board.BoardStyle
import app.lexico.ui.board.PlacingBoard
import app.lexico.ui.board.PlacingRack
import app.lexico.ui.board.TilePlacer
import app.lexico.ui.board.rememberTilePlacer
import app.lexico.ui.common.BoardColumn
import app.lexico.ui.common.GameBar
import app.lexico.ui.common.LocalChat
import app.lexico.ui.common.NOT_IN_A_LINE
import app.lexico.ui.common.Notice
import app.lexico.ui.common.Pausable
import app.lexico.ui.common.rememberNotice

@Composable
fun ClassicScreen(view: ClassicView, style: BoardStyle, actions: ClassicActions, onTheme: (() -> Unit)? = null, onAdjourn: (() -> Unit)? = null) {
  val c = rememberTilePlacer()
  LaunchedEffect(view.board, view.rack, view.moves.size) { c.reset(view.board, view.rack) }
  val dialogs = rememberClassicDialogs(view)
  var message by rememberNotice(view.notice)
  Pausable(view.paused, actions::resume.takeIf { view.status == null }, view.status) {
    HandOff(view) { GameSwipes(view.swipe) { ClassicLayout(view, c, style, actions, dialogs, message, onTheme, onAdjourn) { message = it } } }
  }
  ClassicDialogsShown(view, c, actions, dialogs, style)
}

@Composable
private fun ClassicLayout(
  view: ClassicView, c: TilePlacer, style: BoardStyle, actions: ClassicActions, dialogs: ClassicDialogs, message: String?,
  onTheme: (() -> Unit)?, onAdjourn: (() -> Unit)?, onNotice: (String) -> Unit,
) {
  BoardColumn(
    top = { TopBar(view, actions, dialogs, onTheme, onAdjourn); OpponentBar(view, style) },
    board = { BoardWithBanner(view, c, style) },
    bottom = { MyBar(view, c, style); view.status?.let { Notice(it, bold = true) }; message?.let { Notice(it) }; Controls(view, c, actions, dialogs, onNotice) },
  )
}

@Composable
private fun TopBar(view: ClassicView, actions: ClassicActions, dialogs: ClassicDialogs, onTheme: (() -> Unit)?, onAdjourn: (() -> Unit)?) {
  GameBar(
    bag = view.bag, onExit = actions::exit, onMoves = { dialogs.moves = true }, onBag = { dialogs.bag = true },
    onResign = if (view.end == null && !view.watching) ({ dialogs.resign = true }) else null,
    onPause = if (view.pausable && view.end == null && view.myClock != null && !view.watching) actions::pause else null, onTheme = onTheme,
    watchers = view.watchers, onAdjourn = onAdjourn.takeIf { view.end == null && !view.watching },
    onChat = LocalChat.current?.onOpen?.takeIf { view.watching },
  )
}

@Composable
private fun OpponentBar(view: ClassicView, style: BoardStyle) {
  val onTurn = view.turn == Side.OPPONENT
  PlayerBar(
    name = view.opponent, points = view.opponentScore, clock = view.opponentClock, onTurn = onTurn, thinking = onTurn,
    photo = if (view.local) null else ({ OpponentPhoto(view.opponent, 24.dp) }),
  ) { OpponentRack(view.opponentRack, style) }
}

@Composable
private fun BoardWithBanner(view: ClassicView, c: TilePlacer, style: BoardStyle) {
  Box(contentAlignment = Alignment.Center) {
    PlacingBoard(
      c, style, enabled = view.canArrange, latestScore = view.latestScore, showScore = true, lookUpWhenIdle = true,
      landing = view.moves.lastOrNull()?.side == Side.OPPONENT,
    )
    OpponentBanner(view.moves, view.opponent)
  }
}

@Composable
private fun MyBar(view: ClassicView, c: TilePlacer, style: BoardStyle) {
  PlayerBar(
    name = view.me, points = view.myScore, clock = view.myClock, onTurn = view.turn == Side.ME,
    photo = if (view.watching) ({ OpponentPhoto(view.me, 24.dp) }) else null,
  )
  PlacingRack(c, style, enabled = view.canArrange)
}

@Composable
private fun Controls(view: ClassicView, c: TilePlacer, actions: ClassicActions, dialogs: ClassicDialogs, onNotice: (String) -> Unit) {
  if (view.watching && view.end == null) return WatchPanel(view)
  val end = view.end
  if (end != null) return ResultPanel(
    view, end, onAnalyze = actions::analyze, onAnalyzeEndgame = actions::analyzeEndgame, onExport = actions::export, onMenu = actions::exit,
    onRetry = actions::retry,
  )
  ActionButtons(
    c, TurnState(myTurn = view.turn == Side.ME, bag = view.bag, claimWord = view.claimWord, finalPass = view.finalPass),
    onPlay = { c.placement()?.let(actions::play) ?: onNotice(NOT_IN_A_LINE) },
    onExchange = actions::exchange,
    onPass = { dialogs.pass = true },
    onClaim = { c.recall(); actions.claim() },
  )
  view.swipe?.let { SwipeButtons(it) }
}
