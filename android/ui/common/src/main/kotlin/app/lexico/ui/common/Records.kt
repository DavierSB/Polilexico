package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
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

data class RecordPage(val label: String, val items: List<RecordItem?>) {
  val isEmpty: Boolean get() = items.all { it == null }
}

private val RECORD_TITLES = listOf("Más partidas", "Más victorias", "Scrabble más grande", "Mejor jugada sin scrabble", "Mayor puntuación")

@Composable
fun RecordsDialog(pages: List<RecordPage>?, error: String?, close: () -> Unit) {
  AlertDialog(
    onDismissRequest = close, title = { Text("Récords") },
    text = { RecordsBody(pages, error) },
    confirmButton = { TextButton(onClick = close) { Text("Cerrar") } },
  )
}

@Composable
private fun RecordsBody(pages: List<RecordPage>?, error: String?) {
  if (error != null) return Text(error, color = MaterialTheme.colorScheme.onSurfaceVariant)
  if (pages == null) return CircularProgressIndicator()
  RecordsPager(pages) { RecordsList(it) }
}

@Composable
private fun RecordsList(page: RecordPage) {
  if (page.isEmpty) return NoRecords()
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    RECORD_TITLES.zip(page.items).forEach { (title, item) -> if (item != null) RecordCard(title, item) }
  }
}

@Composable
private fun NoRecords() {
  Box(Modifier.fillMaxWidth().heightIn(min = 120.dp), contentAlignment = Alignment.Center) {
    Text("Sin récords todavía", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
