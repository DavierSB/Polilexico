package app.lexico.mock

import androidx.compose.ui.graphics.Color
import app.lexico.ui.common.AdjournedItem
import app.lexico.ui.common.CorrView
import app.lexico.ui.common.OnlinePanelState
import app.lexico.ui.common.PersonItem
import app.lexico.ui.common.SeekItem

data class Tournament(val name: String, val color: Color)

data class MockGame(
  val rival: String, val country: String, val mine: Int, val theirs: Int, val myTurn: Boolean, val left: String,
  val urgent: Boolean = false, val tournament: Tournament? = null, val leg: String = "", val clocks: Pair<String, String>? = null,
  val bot: Int? = null,
)

val HINENDO = Tournament("Hiñendo", Color(0xFFA58AE0))

val AROIDEAS = Tournament("Aroideas", Color(0xFF6FA8DC))

val GAMES = listOf(
  MockGame("Carmen", "ES", 176, 154, myTurn = true, left = "", clocks = "08:41" to "11:02"),
  MockGame("Marcos", "CU", 98, 140, myTurn = true, left = "1 h 20 min", urgent = true, tournament = HINENDO, leg = "ida"),
  MockGame("Lucía", "AR", 212, 187, myTurn = true, left = "14 h", tournament = HINENDO, leg = "vuelta"),
  MockGame("Ana", "MX", 301, 288, myTurn = false, left = "20 h", tournament = AROIDEAS, leg = "ida"),
  MockGame("Tomás", "ES", 155, 162, myTurn = false, left = "2 d"),
)

private val USER_SEED = System.nanoTime()

val FEW_PEOPLE = listOf(
  PersonItem("Rosa", "UY", busy = false), PersonItem("Pedro", "CL", busy = false),
  PersonItem("Julián", "CO", busy = true, game = "g1"),
).shuffledFor(USER_SEED)

val MANY_PEOPLE = listOf(
  PersonItem("Rosa", "UY", busy = false), PersonItem("Pedro", "CL", busy = false), PersonItem("Carmen", "ES", busy = false),
  PersonItem("Julián", "CO", busy = true, game = "g1"), PersonItem("Elena", "PE", busy = false), PersonItem("Raúl", "VE", busy = false),
  PersonItem("Sofía", "AR", busy = true, game = "g2"), PersonItem("Andrés", "MX", busy = false), PersonItem("Lola", "ES", busy = false),
  PersonItem("Hugo", "UY", busy = true, game = "g1"), PersonItem("Nora", "CL", busy = false), PersonItem("Iván", "CU", busy = false),
  PersonItem("Marta", "AR", busy = false), PersonItem("Óscar", "PE", busy = true, game = "g2"),
).shuffledFor(USER_SEED)

fun List<PersonItem>.shuffledFor(seed: Long): List<PersonItem> {
  val random = kotlin.random.Random(seed)
  val (free, busy) = partition { !it.busy }
  return free.shuffled(random) + busy.shuffled(random)
}

val PEOPLE = listOf(
  PersonItem("Rosa", "UY", busy = false), PersonItem("Pedro", "CL", busy = false),
  PersonItem("Carmen", "ES", busy = false), PersonItem("Julián", "CO", busy = true, game = "g1"),
  PersonItem("Elena", "PE", busy = false), PersonItem("Raúl", "VE", busy = false),
  PersonItem("Sofía", "AR", busy = true, game = "g2"),
).sortedBy { it.busy }

val EXTRA_SEEKS = listOf(
  SeekItem("s2", "Nora", "CL", "Busca rival · 10:00 + 0:30", mine = false),
  SeekItem("s3", "Iván", "CU", "Te reta · Sin tiempo · 1 día", mine = false, to = "yo"),
)

val SEEKS = listOf(
  SeekItem("s0", "Elena", "PE", "Te reta · 15:00 + 1:00", mine = false, to = "yo"),
  SeekItem("s1", "Pedro", "CL", "Busca rival · 20:00 + 1:00", mine = false),
)

private const val HOUR = 3_600_000L

fun panelState(now: Long): OnlinePanelState = OnlinePanelState(
  status = null, inRoom = false, seeks = SEEKS, classic = true,
  adjourned = GAMES.mapIndexed { i, g -> adjourned(i, g, now) }, people = PEOPLE,
)

private fun adjourned(i: Int, g: MockGame, now: Long): AdjournedItem = AdjournedItem(
  id = "c$i", opponent = g.rival, country = g.country, online = true, untimed = true,
  turn = CorrView(deadlineMs = 24 * HOUR, dueAt = now + dueIn(g), myTurn = g.myTurn, myScore = g.mine, rivalScore = g.theirs),
)

private fun dueIn(g: MockGame): Long = when {
  g.urgent -> HOUR + HOUR / 3
  g.left == "2 d" -> 48 * HOUR
  g.left == "20 h" -> 20 * HOUR
  else -> 14 * HOUR
}
