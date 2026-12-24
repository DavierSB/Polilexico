package app.lexico.ui.games

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lexico.ui.board.BoardStyle
import app.lexico.ui.common.BagDialog
import app.lexico.ui.common.BagIcon
import app.lexico.ui.common.BarIconButton
import app.lexico.ui.common.BarTextButton
import app.lexico.ui.common.EfficiencyDialog
import app.lexico.ui.common.ExportButton
import app.lexico.ui.common.Header
import app.lexico.ui.common.LexicoIcons
import app.lexico.ui.common.SpreadDialog
import app.lexico.ui.common.ThemeButton

@Composable
fun ReviewScreen(
  review: ReviewView, style: BoardStyle, sessions: EndgameSessions?, preEndgames: PreEndgameAnalyses?, rankings: TurnRankings?, atEndgame: Boolean,
  onBack: () -> Unit, onExport: (() -> Unit)? = null, onReplay: (() -> Unit)? = null, onTheme: () -> Unit,
) {
  var page by remember { mutableIntStateOf(firstPage(review, atEndgame)) }
  var dialog by remember { mutableStateOf(if (review.turns.isEmpty() || atEndgame) ReviewDialog.NONE else ReviewDialog.OPENING) }
  val go = { i: Int -> page = i.coerceIn(0, review.turns.lastIndex) }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Header(title(review.turns.getOrNull(page)), onBack, titleLines = 2, chip = false) { ReviewActions(review.turns.getOrNull(page)?.bag, chartName(review), onTheme) { dialog = it } }
    if (review.turns.isEmpty()) return@Column Text("La partida no tiene turnos.")
    BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
      val height = maxHeight
      Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState())) { TurnPage(review, page, sessions, preEndgames, rankings, style, height, go) }
    }
  }
  ReviewDialogShown(dialog, review, page, go, onExport, onReplay) { dialog = ReviewDialog.NONE }
}

private fun firstPage(review: ReviewView, atEndgame: Boolean): Int {
  val endgame = endgameStart(review).takeIf { atEndgame }
  return (endgame ?: review.startTurn).coerceIn(0, maxOf(0, review.turns.lastIndex))
}

private fun endgameStart(review: ReviewView): Int? = review.turns.indexOfFirst { it.endgame }.takeIf { it >= 0 }

private fun title(turn: ReviewTurnView?): String = if (turn?.endgame == true) "Análisis del final" else "Análisis"

private enum class ReviewDialog { NONE, OPENING, ADVANTAGE, MOVES, BAG }

@Composable
private fun ReviewActions(bag: Int?, chart: String, onTheme: () -> Unit, open: (ReviewDialog) -> Unit) {
  BarTextButton("Movidas") { open(ReviewDialog.MOVES) }
  ThemeButton(onTheme)
  BarIconButton(LexicoIcons.Chart, chart) { open(ReviewDialog.ADVANTAGE) }
  bag?.let { BagIcon(it) { open(ReviewDialog.BAG) } }
}

@Composable
private fun ReviewDialogShown(
  dialog: ReviewDialog, review: ReviewView, page: Int, go: (Int) -> Unit, onExport: (() -> Unit)?, onReplay: (() -> Unit)?, close: () -> Unit,
) {
  when (dialog) {
    ReviewDialog.OPENING -> OpeningChart(review, page, go, onExport, onReplay, close)
    ReviewDialog.ADVANTAGE -> ChartShown(review, page, go, close)
    ReviewDialog.MOVES -> ReviewMovesDialog(review.moves, close) { go(it); close() }
    ReviewDialog.BAG -> TurnBag(review, review.turns[page], close)
    ReviewDialog.NONE -> Unit
  }
}

@Composable
private fun ChartShown(review: ReviewView, page: Int, go: (Int) -> Unit, close: () -> Unit, actions: (@Composable () -> Unit)? = null) {
  val efficiency = review.efficiency
  if (efficiency != null) EfficiencyDialog(efficiency, close, page, go, actions) else SpreadDialog(review.spread, close, page, go, actions)
}

@Composable
private fun OpeningChart(review: ReviewView, page: Int, go: (Int) -> Unit, onExport: (() -> Unit)?, onReplay: (() -> Unit)?, close: () -> Unit) {
  val endgame = endgameStart(review).takeIf { review.efficiency == null }
  val replay = onReplay?.let { r -> { close(); r() } }
  val choices = endgame?.let { e -> @Composable { ReviewChoices({ go(review.startTurn); close() }, { go(e); close() }, replay) } }
  val export = onExport?.let { export -> @Composable { ExportButton { close(); export() } } }
  if (choices == null && export == null) return ChartShown(review, page, go, close)
  ChartShown(review, page, go, close) { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { choices?.invoke(); export?.invoke() } }
}

@Composable
private fun ReviewChoices(onGame: () -> Unit, onEndgame: () -> Unit, onReplay: (() -> Unit)?) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Button(onClick = onGame, Modifier.fillMaxWidth()) { Text("Analizar partida") }
    Button(onClick = onEndgame, Modifier.fillMaxWidth()) { Text("Analizar final") }
    onReplay?.let { Button(onClick = it, Modifier.fillMaxWidth()) { Text("Volver a jugar") } }
  }
}

private fun chartName(review: ReviewView): String = if (review.efficiency != null) "Eficiencia" else "Ventaja"

@Composable
private fun TurnBag(review: ReviewView, turn: ReviewTurnView, close: () -> Unit) {
  if (review.classic) BagDialog(turn.bag, turn.unseen.size - turn.bag, turn.unseen, close) else BagDialog(turn.unseen.size, null, turn.unseen, close)
}
