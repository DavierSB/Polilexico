package app.lexico.mock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import app.lexico.ui.common.Header

@Composable
fun ClassicMock(variant: String, pending: (String) -> Unit, back: () -> Unit, go: (String) -> Unit) = ClassicTabsScreen(variant, pending, back, go)

@Composable
private fun ClassicTabsScreen(variant: String, pending: (String) -> Unit, back: () -> Unit, go: (String) -> Unit) {
  var tab by remember { mutableIntStateOf(1) }
  var option by remember { mutableIntStateOf((variant.toIntOrNull() ?: 1) - 1) }
  Frame("Clásica", back, { HistoryButton(pending) }) {
    ClassicTabs(tab) { tab = it }
    if (tab == 1) VariantPicker(option) { option = it }
    Box(Modifier.weight(1f)) { if (tab == 1) OnlineScreen(option, pending, go) { tab = 0 } else LocalPlaceholder() }
  }
}

@Composable
fun Frame(title: String, back: () -> Unit, extra: @Composable () -> Unit = {}, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
  Surface(Modifier.fillMaxSize()) {
    Column(Modifier.safeDrawingPadding().padding(horizontal = 12.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Header(title, back) { extra() }
      content()
    }
  }
}

@Composable
private fun HistoryButton(pending: (String) -> Unit) {
  IconButton(onClick = { pending("Historial") }) {
    Icon(painterResource(R.drawable.ic_history), "Historial", Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

@Composable
private fun ClassicTabs(selected: Int, select: (Int) -> Unit) {
  PrimaryTabRow(selectedTabIndex = selected) {
    Tab(selected = selected == 0, onClick = { select(0) }, text = { Text("Local") })
    Tab(selected = selected == 1, onClick = { select(1) }, text = { Text("En línea (8)") })
  }
}

@Composable
private fun VariantPicker(selected: Int, select: (Int) -> Unit) {
  Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Text("Caso:", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    VARIANTS.forEachIndexed { i, name -> FilterChip(selected = i == selected, onClick = { select(i) }, label = { Text(name) }) }
  }
}

@Composable
private fun LocalPlaceholder() {
  Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
    Text("Igual que ahora", color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
}

private val VARIANTS = listOf("Pocos", "Muchos", "Sin ofertas ni partidas", "Sin conectados", "Nada")
