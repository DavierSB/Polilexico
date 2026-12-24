package app.lexico.game.modes.duplicate

import app.lexico.game.engine.moveText
import app.lexico.game.engine.parseBoard
import app.lexico.go.duplicate.Attempt
import app.lexico.go.duplicate.Match
import app.lexico.model.Board

internal class PoliReader(match: Match) : DuplicateReader(match) {
  override fun read(): DuplicateState {
    val state = super.read()
    return state.copy(rounds = state.rounds.mapIndexed { i, r -> r.copy(top = top(i)) })
  }

  override fun roundBoard(index: Int): Board? = match.game().roundBoard(index.toLong()).takeIf { it.isNotEmpty() }?.let { parseBoard(it) }

  private fun top(index: Int): List<TopPlay> {
    val game = match.game()
    val board = roundBoard(index) ?: return emptyList()
    val turn = game.turnAt(index.toLong())
    return (0 until game.roundTopCount(index.toLong())).mapNotNull { game.roundTopAt(index.toLong(), it) }.map { topPlay(board, it, turn.humanCoords, turn.humanTiles) }
  }

  private fun topPlay(board: Board, a: Attempt, coords: String, tiles: String): TopPlay =
    TopPlay(moveText(board, "${a.coords} ${a.tiles}"), a.score.toInt(), a.coords == coords && a.tiles == tiles)
}
