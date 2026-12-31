package app.lexico.navigation

import app.lexico.online.AdjournedGame
import app.lexico.online.Lobby

internal data class CurrentGame(val rival: String, val mine: Int, val theirs: Int, val myTurn: Boolean, val id: String? = null)

internal data class Neighbours(val previous: AdjournedGame, val next: AdjournedGame)

internal fun nextGame(lobby: Lobby, current: CurrentGame): AdjournedGame? = waitingGames(untimedGames(lobby), current).firstOrNull()

internal fun neighbours(lobby: Lobby, current: CurrentGame): Neighbours? {
  val untimed = untimedGames(lobby)
  val waiting = waitingGames(untimed, current).ifEmpty { return null }
  val played = untimed.find { isCurrent(it, current) } ?: return Neighbours(waiting.last(), waiting.first())
  return Neighbours(
    previous = waiting.lastOrNull { oldestFirst.compare(it, played) < 0 } ?: waiting.last(),
    next = waiting.firstOrNull { oldestFirst.compare(it, played) > 0 } ?: waiting.first(),
  )
}

private fun untimedGames(lobby: Lobby): List<AdjournedGame> =
  lobby.adjourned.filter { it.untimed && !it.duplicate && it.result.isEmpty() }

private fun waitingGames(untimed: List<AdjournedGame>, current: CurrentGame): List<AdjournedGame> {
  val stale = current.id == null && untimed.none { isCurrent(it, current) }
  val others = untimed.filter { it.turn.myTurn && !isCurrent(it, current) && !(stale && it.opponent == current.rival) }
  return others.ifEmpty { twins(untimed, current) }.sortedWith(oldestFirst)
}

private fun twins(untimed: List<AdjournedGame>, current: CurrentGame): List<AdjournedGame> =
  untimed.filter { current.id == null && it.turn.myTurn && isCurrent(it, current) }.takeIf { it.size > 1 }.orEmpty()

private val oldestFirst = compareBy<AdjournedGame>({ it.turn.dueAt - it.turn.deadlineMs }, { it.id })

private fun isCurrent(a: AdjournedGame, current: CurrentGame): Boolean =
  if (current.id != null) a.id == current.id else looksLike(a, current)

private fun looksLike(a: AdjournedGame, current: CurrentGame): Boolean =
  current == CurrentGame(a.opponent, a.turn.myScore, a.turn.rivalScore, a.turn.myTurn)
