package app.lexico.game.modes.classic

import app.lexico.game.Outcome
import app.lexico.model.Board

data class ClassicState(
  val board: Board,
  val rack: List<String>,
  val opponentTiles: Int,
  val opponentRack: List<String>,
  val myScore: Int,
  val opponentScore: Int,
  val myTurn: Boolean,
  val bag: Int,
  val unseen: List<String>,
  val moves: List<PlayedMove>,
  val clocks: ClassicClocks?,
  val paused: Boolean,
  val result: ClassicResult?,
  val botError: String?,
  val flipped: Boolean = false,
  val claimable: Boolean = false,
  val finalPass: Boolean = false,
  val claim: ClaimNews? = null,
)

data class ClaimNews(
  val seq: Int, val upheld: Boolean, val byMe: Boolean, val words: List<String>, val invalid: List<String>, val score: Int,
)

enum class MoveKind { PLACEMENT, PASS, EXCHANGE, INVALID }

data class PlayedMove(
  val byMe: Boolean,
  val kind: MoveKind,
  val coords: String,
  val tiles: String,
  val tileCount: Int,
  val score: Int,
  val myTotal: Int,
  val opponentTotal: Int,
  val text: String,
  val words: List<String> = emptyList(),
)

enum class Side { ME, OPPONENT }

data class ClassicClocks(
  val myMs: Long,
  val myOvertimeMs: Long,
  val opponentMs: Long,
  val opponentOvertimeMs: Long,
  val running: Side?,
)

data class ClassicResult(
  val outcome: Outcome, val lostOnTime: Boolean, val rivalLostOnTime: Boolean, val ending: ClassicEnding?, val myTimePenalty: Int, val opponentTimePenalty: Int,
  val recordPath: String,
  val resigned: Boolean = false,
)

enum class EndReason { WENT_OUT, PASSES, NEUTRAL_TURNS }

data class ClassicEnding(val reason: EndReason, val myDelta: Int, val opponentDelta: Int)
