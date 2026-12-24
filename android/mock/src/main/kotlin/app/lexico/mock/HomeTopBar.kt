package app.lexico.mock

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.lexico.ui.common.Mulish

@Composable
fun HomeTopBar(pending: (String) -> Unit) {
  Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
    TextButton(onClick = { pending("Menú") }) { Text("☰", fontSize = 22.sp) }
    Logo(Modifier.padding(start = 4.dp).weight(1f))
    IconButton(onClick = { pending("Mensajes") }) { Icon(painterResource(R.drawable.ic_chat), "Mensajes") }
    OnlineChip { pending("En línea") }
  }
}

@Composable
private fun Logo(modifier: Modifier) {
  Row(modifier, verticalAlignment = Alignment.CenterVertically) {
    Image(painterResource(R.drawable.logo_shell), null, Modifier.width(26.dp))
    Text("Poliléxico", Modifier.padding(start = 6.dp), color = MaterialTheme.colorScheme.primary,
      fontFamily = Mulish, fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = (-0.03).em, maxLines = 1, softWrap = false)
  }
}

@Composable
private fun OnlineChip(onClick: () -> Unit) {
  AssistChip(onClick, label = { Text("En línea · 3", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false) },
    leadingIcon = { Box(Modifier.size(8.dp).background(ONLINE_GREEN, CircleShape)) })
}

private val ONLINE_GREEN = Color(0xFF2E9E5B)
