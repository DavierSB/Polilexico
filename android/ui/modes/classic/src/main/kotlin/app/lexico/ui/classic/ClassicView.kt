package app.lexico.ui.classic

import app.lexico.model.Placement
import app.lexico.model.Board
import app.lexico.ui.common.PersonItem

enum class Side { ME, OPPONENT }

sealed interface OpponentRack {
  data class Hidden(val tiles: Int) : OpponentRack
  data class Visible(val tiles: List<String>) : OpponentRack
}

data class Clock(val remainingMs: Long, val overtimeMs: Long) {
  val inOvertime: Boolean get() = remainingMs < 0
}

enum class MoveType { PLACEMENT, PASS, EXCHANGE, INVALID }

data class Move(
  val side: Side,
  val type: MoveType,
  val text: String = "",
  val tiles: Int = 0,
  val points: Int = 0,
  val myTotal: Int,
  val opponentTotal: Int,
  val words: List<String> = emptyList(),
  val letters: List<String> = emptyList(),
) {
  val isBingo: Boolean get() = type == MoveType.PLACEMENT && tiles == BINGO_TILES
}

private const val BINGO_TILES = 7

data class GameEnd(
  val winner: Side?,
  val byTimeout: Boolean = false,
  val byResign: Boolean = false,
  val ending: Ending? = null,
  val myTimePenalty: Int = 0,
  val opponentTimePenalty: Int = 0,
) {
  val timePenalized: Boolean get() = myTimePenalty != 0 || opponentTimePenalty != 0
}

data class ClaimVerdict(
  val seq: Int, val upheld: Boolean, val mine: Boolean, val words: List<String>, val invalid: List<String>, val points: Int,
)

enum class EndingReason { WENT_OUT, PASSES, NEUTRAL_TURNS }

data class Ending(val reason: EndingReason, val myDelta: Int, val opponentDelta: Int)

internal fun signed(n: Int): String = if (n > 0) "+$n" else "$n"

data class ClassicView(
  val opponent: String,
  val board: Board,
  val rack: List<String>,
  val opponentRack: OpponentRack,
  val myScore: Int,
  val opponentScore: Int,
  val turn: Side?,
  val myClock: Clock? = null,
  val opponentClock: Clock? = null,
  val bag: Int,
  val unseen: List<String>,
  val moves: List<Move>,
  val end: GameEnd? = null,
  val notice: String? = null,
  val paused: Boolean = false,
  val me: String = "Tú",
  val local: Boolean = false,
  val handOff: Boolean = local,
  val status: String? = null,
  val pausable: Boolean = true,
  val watching: Boolean = false,
  val watchers: List<PersonItem> = emptyList(),
  val claimWord: String? = null,
  val finalPass: Boolean = false,
  val finalDeadline: Long? = null,
  val claim: ClaimVerdict? = null,
  val retryable: Boolean = false,
  val afterMove: AfterMove? = null,
  val swipe: GameSwipe? = null,
) {
  val canArrange: Boolean get() = end == null && !watching
  val latestScore: Int? get() = moves.lastOrNull { it.type == MoveType.PLACEMENT }?.points
}

class AfterMove(val next: (() -> Unit)?)

interface ClassicActions {
  fun play(placement: Placement)
  fun exchange(tiles: List<String>)
  fun pass()
  fun claim() {}
  fun resign()
  fun exit()
  fun analyze()
  fun analyzeEndgame()
  fun export()
  fun retry() {}
  fun pause()
  fun resume()
}
