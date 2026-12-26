package app.lexico.navigation

import app.lexico.online.AdjournedGame
import app.lexico.online.CorrTurn
import app.lexico.online.Lobby
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NextGameTest {
  private val current = CurrentGame("Ana", 20, 0, myTurn = false)

  private fun game(id: String, rival: String, start: Long, mine: Int = 0, theirs: Int = 0, myTurn: Boolean = true, deadline: Long = 100) =
    AdjournedGame(id, rival, "CU", online = false, untimed = true, turn = CorrTurn(deadline, start + deadline, myTurn, mine, theirs))

  private fun next(vararg games: AdjournedGame) = nextGame(Lobby(adjourned = games.toList()), current)?.id

  @Test fun longestWaitingGoesFirstWhateverItsDeadline() =
    assertEquals("old", next(game("new", "Beto", 50, deadline = 10), game("old", "Carla", 5, deadline = 900)))

  @Test fun gamesWithoutMyTurnTimedOrFinishedAreSkipped() = assertNull(
    next(game("a", "Beto", 1, myTurn = false), game("b", "Beto", 1).copy(untimed = false), game("c", "Beto", 1).copy(result = "win"), game("d", "Beto", 1).copy(duplicate = true)),
  )

  @Test fun staleLobbyNeverOffersTheGameJustPlayed() = assertNull(next(game("here", "Ana", 1)))

  @Test fun otherGameWithTheSameRivalIsOffered() =
    assertEquals("back", next(game("here", "Ana", 9, mine = 20, myTurn = false), game("back", "Ana", 3)))
}
