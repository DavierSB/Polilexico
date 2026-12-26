package app.lexico.ui.common

import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Test

class TournamentRulesTest {
  private val closes = GregorianCalendar(2026, 11, 28, 12, 0).timeInMillis
  private val ends = GregorianCalendar(2027, 0, 8, 12, 0).timeInMillis

  private fun tour(state: String, closesAt: Long = closes, endsAt: Long = ends, joined: Boolean = true, test: Boolean = false) =
    TourItem("t", "Zotes", test, state, 5, joined, closesAt = closesAt, endsAt = endsAt)

  @Test
  fun scheduleFollowsTheState() {
    assertEquals("24 h por jugada · dura 2 semanas", scheduleText(tour("open", 0, 0)))
    assertEquals("24 h por jugada · inscripción hasta el 28 dic · termina el 8 ene", scheduleText(tour("open")))
    assertEquals("24 h por jugada · termina el 8 ene", scheduleText(tour("playing")))
  }

  @Test
  fun onlyUnfinishedJoinedTournamentsCount() {
    val others = listOf(tour("ended"), tour("playing", test = true), tour("open", joined = false))
    assertEquals(false, atTourLimit(others + tour("playing")))
    assertEquals(true, atTourLimit(others + tour("playing") + tour("open")))
  }
}
