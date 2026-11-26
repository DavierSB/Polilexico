package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun RowScope.MoveCell(text: String, points: Int, total: Int, struck: Boolean = false, hit: Boolean = false, bingo: Boolean = false) {
  Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
    MoveText(text, Modifier.weight(1f), bingo = bingo, struck = struck)
    MovePoints(points, hit, bingo)
    TotalBadge(total)
  }
}

@Composable
fun MovesSeparator() {
  Text("|", Modifier.padding(horizontal = 3.dp), color = MaterialTheme.colorScheme.outline, fontSize = 12.sp)
}

@Composable
fun TotalBadge(total: Int) {
  Text(
    "$total", Modifier.background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp)).padding(horizontal = 5.dp, vertical = 1.dp),
    color = MaterialTheme.colorScheme.onPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1,
  )
}

fun mainWord(text: String): String = text.substringAfter(' ', text)

@Composable
private fun MovePoints(points: Int, hit: Boolean, bingo: Boolean) {
  val marked = hit || bingo
  Text(
    "$points" + if (hit) "✓" else "", Modifier.padding(horizontal = 3.dp), fontSize = 12.sp, maxLines = 1,
    color = if (marked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight = if (marked) FontWeight.Bold else FontWeight.Normal,
  )
}
