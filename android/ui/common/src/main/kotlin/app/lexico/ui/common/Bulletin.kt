package app.lexico.ui.common

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun Bulletin(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
  Surface(
    onClick = onClick, modifier = modifier.widthIn(max = 520.dp), shape = RoundedCornerShape(14.dp),
    color = MaterialTheme.colorScheme.inverseSurface, contentColor = MaterialTheme.colorScheme.inverseOnSurface, shadowElevation = 8.dp,
  ) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 12.dp), fontWeight = FontWeight.Medium)
  }
}
