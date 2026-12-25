package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class RecordItem(val name: String, val country: String, val value: Int, val word: String = "", val open: (() -> Unit)? = null)

private val RECORD_TITLES = listOf("Más partidas", "Más victorias", "Scrabble más grande", "Mejor jugada sin scrabble", "Mayor puntuación")

@Composable
fun RecordsDialog(records: List<RecordItem?>?, error: String?, close: () -> Unit) {
  AlertDialog(
    onDismissRequest = close, title = { Text("Récords") },
    text = { RecordsBody(records, error) },
    confirmButton = { TextButton(onClick = close) { Text("Cerrar") } },
  )
}

@Composable
private fun RecordsBody(records: List<RecordItem?>?, error: String?) {
  if (error != null) return Text(error, color = MaterialTheme.colorScheme.onSurfaceVariant)
  if (records == null) return CircularProgressIndicator()
  Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    RECORD_TITLES.zip(records).forEach { (title, item) -> if (item != null) RecordCard(title, item) }
  }
}

@Composable
private fun RecordCard(title: String, item: RecordItem) {
  val open = item.open
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
      .then(if (open != null) Modifier.clickable(onClick = open) else Modifier).padding(12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    PersonAvatar(item.name, item.country, size = 44.dp)
    Column(Modifier.weight(1f)) {
      Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      NameFlag(item.name, item.country)
    }
    RecordValue(item)
  }
}

@Composable
private fun RecordValue(item: RecordItem) {
  Column(horizontalAlignment = Alignment.End) {
    Text(item.value.toString(), fontSize = 24.sp, fontWeight = FontWeight.Black, color = MaterialTheme.colorScheme.primary)
    if (item.word.isNotEmpty()) Text(item.word, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}
