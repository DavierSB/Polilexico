package app.lexico.games

import app.lexico.game.records.GameReview
import app.lexico.game.records.ReviewMark
import app.lexico.game.records.ReviewTurn
import app.lexico.game.storage.Mode
import app.lexico.ui.common.mainWord
import app.lexico.ui.games.MovesRow
import app.lexico.ui.games.MovesTable
import app.lexico.ui.games.PlayedMove

private const val ME = "Tú"

internal fun movesTable(review: GameReview, me: String, opponent: String): MovesTable =
  if (review.game.mode == Mode.DUPLICATE) duplicateTable(review) else classicTable(review, me, opponent)

private fun duplicateTable(review: GameReview): MovesTable = MovesTable(review.game.opponent, ME, review.turns.mapIndexed(::duplicateRow))

private fun duplicateRow(i: Int, t: ReviewTurn): MovesRow {
  val master = t.marks.find { it.who != ME }?.let { played(it, t.opponentScore) }
  val mine = t.marks.find { it.who == ME }?.let { played(it, t.myScore) }
  return MovesRow(i, master, mine?.copy(hit = hit(mine, master)))
}

private fun hit(mine: PlayedMove, master: PlayedMove?): Boolean = !mine.struck && mine.points > 0 && mine.points == master?.points

private fun classicTable(review: GameReview, me: String, opponent: String): MovesTable {
  val names = if (review.humanStarts) me to opponent else opponent to me
  val rows = review.turns.foldIndexed(mutableListOf<MovesRow>()) { i, rows, t -> rows.apply { place(i, t, review) } }
  return MovesTable(names.first, names.second, rows)
}

private fun MutableList<MovesRow>.place(i: Int, t: ReviewTurn, review: GameReview) {
  val mine = t.player != review.game.opponent
  val move = t.marks.firstOrNull()?.let { played(it, if (mine) t.myScore else t.opponentScore) } ?: return
  val last = lastOrNull()
  when {
    mine == review.humanStarts -> add(MovesRow(i, move, null))
    last == null || last.right != null -> add(MovesRow(i, null, move))
    else -> this[lastIndex] = last.copy(right = move)
  }
}

private fun played(mark: ReviewMark, before: Int): PlayedMove {
  val struck = mark.move.invalid && mark.move.text.contains(' ')
  return PlayedMove(if (struck) mainWord(mark.move.text) else mark.move.text, mark.move.score, before + mark.move.score, struck)
}
