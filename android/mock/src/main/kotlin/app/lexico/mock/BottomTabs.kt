package app.lexico.mock

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp

@Composable
fun BottomTabs(current: String, go: (String) -> Unit) {
  NavigationBar {
    Tab("Personas", R.drawable.ic_people, SKY, current, go)
    Tab("Minijuegos", R.drawable.ic_puzzle, GREEN, current, go)
    Tab("Torneos", R.drawable.ic_trophy, GOLD, current, go)
    Tab("Partidas", R.drawable.ic_history, CORAL, current, go)
    Tab("Diccionario", R.drawable.ic_book, CREAM, current, go)
  }
}

@Composable
private fun RowScope.Tab(name: String, icon: Int, tint: Color, current: String, go: (String) -> Unit) {
  NavigationBarItem(
    selected = name == current, onClick = { go(name) },
    icon = { Icon(painterResource(icon), null, Modifier.size(ICON), tint = tint) },
    label = { Text(name, maxLines = 1, softWrap = false) },
  )
}

private val ICON = 28.dp

private val SKY = Color(0xFF74ACDF)

private val GREEN = Color(0xFF8CC56B)

private val GOLD = Color(0xFFFFC85A)

private val CORAL = Color(0xFFDE5445)

private val CREAM = Color(0xFFF5E6CC)
