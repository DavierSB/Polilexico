package app.lexico.game.modes.classic

import app.lexico.game.Outcome
import app.lexico.game.engine.moveText
import app.lexico.game.engine.parseBoard
import app.lexico.game.engine.placedSquares
import app.lexico.game.engine.rackTiles
import app.lexico.go.classic.Claim
import app.lexico.go.classic.Classic
import app.lexico.go.classic.Clocks
import app.lexico.go.classic.Game
import app.lexico.go.classic.Match
import app.lexico.go.classic.Move
import app.lexico.go.classic.Result
import app.lexico.go.classic.Status
import app.lexico.model.Board
import app.lexico.model.Position

internal class ClassicReader(private val match: Match, private val seat: Seat = Seat.SHARED) {
  fun read(): ClassicState {
    val game = match.game()
    val status = game.status()
    val board = parseBoard(game.board())
    val moves = moves(game, board)
    return ClassicState(
      board = parseBoard(game.board(), latestSquares(moves)), rack = rackTiles(game.rack()),
      opponentTiles = status.opponentTiles.toInt(), opponentRack = rackTiles(game.opponentRack()),
      myScore = status.humanScore.toInt(), opponentScore = status.botScore.toInt(), myTurn = status.humanToMove,
      bag = status.bagCount.toInt(), unseen = rackTiles(game.unseen()),
      moves = moves, clocks = clocks(false),
      paused = match.paused(), result = game.result()?.let(::result), botError = match.botError().ifEmpty { null },
      claimable = game.claimable(), finalPass = game.finalPass(), claim = game.lastClaim()?.let(::claimNews),
    ).let { if (seenByRival(game, status)) it.flipped() else it }.let { it.copy(unseen = unseenBy(it.board, it.rack)) }
  }

  fun clocks(flipped: Boolean): ClassicClocks? = match.clocks()?.let(::clocks)?.let { if (flipped) it.flipped() else it }

  private fun seenByRival(game: Game, status: Status): Boolean = when (seat) {
    Seat.SHARED -> game.local() && !status.over && !status.humanToMove
    Seat.HOST -> false
    Seat.GUEST -> true
  }

  private fun moves(game: Game, board: Board): List<PlayedMove> =
    (0 until game.moveCount()).map { playedMove(board, game.moveAt(it)) }

  private fun playedMove(board: Board, m: Move): PlayedMove = PlayedMove(
    byMe = m.byHuman, kind = moveKind(m.kind), coords = m.coords, tiles = m.tiles, tileCount = m.tileCount.toInt(),
    score = m.score.toInt(), myTotal = m.humanTotal.toInt(), opponentTotal = m.botTotal.toInt(),
    text = moveText(board, "${m.coords} ${m.tiles}"), words = m.words.split(" ").filter { it.isNotEmpty() },
  )

  private fun claimNews(c: Claim): ClaimNews =
    ClaimNews(c.seq.toInt(), c.upheld, c.byHuman, words(c.words), words(c.invalid), c.score.toInt())

  private fun words(text: String): List<String> = text.split(" ").filter { it.isNotEmpty() }

  private fun clocks(c: Clocks): ClassicClocks =
    ClassicClocks(c.humanMs, c.humanOvertimeMs, c.botMs, c.botOvertimeMs, running(c.running))

  private fun result(r: Result): ClassicResult = ClassicResult(Outcome.of(r.outcome), r.lostOnTime, r.rivalLostOnTime, ending(r), r.humanTime.toInt(), r.botTime.toInt(), r.recordPath, r.resigned)

  private fun ending(r: Result): ClassicEnding? =
    endReason(r.endReason)?.let { ClassicEnding(it, r.humanDelta.toInt(), r.botDelta.toInt()) }

  private fun endReason(reason: String): EndReason? = when (reason) {
    Classic.EndOut -> EndReason.WENT_OUT
    Classic.EndPasses -> EndReason.PASSES
    Classic.EndNeutral -> EndReason.NEUTRAL_TURNS
    else -> null
  }

  private fun latestSquares(moves: List<PlayedMove>): Set<Position> =
    moves.lastOrNull()?.takeIf { it.kind == MoveKind.PLACEMENT }?.let { placedSquares(it.coords, it.tiles) }.orEmpty()

  private fun moveKind(kind: String): MoveKind = when (kind) {
    "play" -> MoveKind.PLACEMENT
    "exchange" -> MoveKind.EXCHANGE
    "invalid" -> MoveKind.INVALID
    else -> MoveKind.PASS
  }

  private fun running(side: String): Side? = when (side) {
    Classic.RunningHuman -> Side.ME
    Classic.RunningBot -> Side.OPPONENT
    else -> null
  }

}
