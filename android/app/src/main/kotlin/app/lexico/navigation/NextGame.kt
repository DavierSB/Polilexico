package app.lexico.navigation

import app.lexico.online.AdjournedGame
import app.lexico.online.Lobby

internal data class CurrentGame(val rival: String, val mine: Int, val theirs: Int, val myTurn: Boolean)

internal fun nextGame(lobby: Lobby, current: CurrentGame): AdjournedGame? {
  val untimed = lobby.adjourned.filter { it.untimed && !it.duplicate && it.result.isEmpty() }
  val played = untimed.find { isCurrent(it, current) }
  return untimed.filter { it.turn.myTurn && if (played != null) it.id != played.id else it.opponent != current.rival }
    .minByOrNull { it.turn.dueAt - it.turn.deadlineMs }
}

private fun isCurrent(a: AdjournedGame, current: CurrentGame): Boolean =
  current == CurrentGame(a.opponent, a.turn.myScore, a.turn.rivalScore, a.turn.myTurn)
