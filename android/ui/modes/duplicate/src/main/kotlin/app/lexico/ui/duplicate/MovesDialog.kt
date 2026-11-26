package app.lexico.ui.duplicate

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lexico.ui.common.MoveCell
import app.lexico.ui.common.MovesSeparator
import app.lexico.ui.common.moveNumberWidth
import app.lexico.ui.common.MovesTableDialog

@Composable
fun MovesDialog(rounds: List<Round>, second: String = "Tú", close: () -> Unit) {
  val rows = remember(rounds) { withTotals(rounds) }
  MovesTableDialog(rows, header = { MovesHeader(second) }, close = close) { _, row -> RoundRow(row) }
}

private class RoundLine(val round: Round, val masterTotal: Int, val myTotal: Int)

private fun withTotals(rounds: List<Round>): List<RoundLine> {
  var master = 0
  var mine = 0
  return rounds.map { RoundLine(it, (master + it.master.points).also { t -> master = t }, (mine + it.mine.points).also { t -> mine = t }) }
}

@Composable
private fun MovesHeader(second: String) {
  Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
    Text("#", Modifier.width(moveNumberWidth()), fontSize = 11.sp, fontWeight = FontWeight.Bold)
    Text("Máster", Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
    MovesSeparator()
    Text(second, Modifier.weight(1f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
  }
}

@Composable
private fun RoundRow(line: RoundLine) {
  val round = line.round
  Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("${round.number}", Modifier.width(moveNumberWidth()), fontSize = 11.sp)
    PlayCell(round.master, line.masterTotal)
    MovesSeparator()
    PlayCell(round.mine, line.myTotal, hit = round.hit)
  }
}

@Composable
private fun RowScope.PlayCell(play: RoundPlay, total: Int, hit: Boolean = false) {
  MoveCell(play.text, play.points, total, struck = play.struck, hit = hit, bingo = play.bingo)
}
