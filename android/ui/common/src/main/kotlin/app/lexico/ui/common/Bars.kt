package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val LocalHomeButton = staticCompositionLocalOf<(@Composable () -> Unit)?> { null }

val LocalOnlineChip = staticCompositionLocalOf<(@Composable (compact: Boolean) -> Unit)?> { null }

@Composable
fun GameBar(
  bag: Int,
  onExit: () -> Unit,
  onMoves: () -> Unit,
  onBag: () -> Unit,
  onResign: (() -> Unit)?,
  onPause: (() -> Unit)? = null,
  onTheme: (() -> Unit)? = null,
  onStandings: (() -> Unit)? = null,
  watchers: List<PersonItem> = emptyList(),
  onAdjourn: (() -> Unit)? = null,
  onChat: (() -> Unit)? = null,
  onChart: (() -> Unit)? = null,
) {
  val options = barOptions(onTheme, onAdjourn, onChart, onStandings, onChat, onResign)
  BoxWithConstraints(Modifier.fillMaxWidth().height(44.dp)) {
    val compact = maxWidth < fullChipWidth(onPause != null, watchers.isNotEmpty(), options.isNotEmpty())
    Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
      ExitButton(onExit)
      WatchersButton(watchers)
      Spacer(Modifier.weight(1f))
      LocalOnlineChip.current?.invoke(compact)
      Spacer(Modifier.weight(1f))
      if (onPause != null) PauseButton(onPause)
      BarIconButton(LexicoIcons.Moves, "Movidas", onMoves)
      if (options.isNotEmpty()) OptionsButton(options)
      BagIcon(bag, onBag)
    }
  }
}

class BarOption(val label: String, val danger: Boolean = false, val action: () -> Unit)

private fun barOptions(
  onTheme: (() -> Unit)?, onAdjourn: (() -> Unit)?, onChart: (() -> Unit)?, onStandings: (() -> Unit)?, onChat: (() -> Unit)?, onResign: (() -> Unit)?,
): List<BarOption> = listOfNotNull(
  onTheme?.let { BarOption("Tema", action = it) },
  onChat?.let { BarOption("Mensaje", action = it) },
  onStandings?.let { BarOption("Posiciones", action = it) },
  onChart?.let { BarOption("Evolución", action = it) },
  onAdjourn?.let { BarOption("Aplazar", action = it) },
  onResign?.let { BarOption("Abandonar", danger = true, action = it) },
)

private fun fullChipWidth(pause: Boolean, watchers: Boolean, options: Boolean): Dp =
  FULL_CHIP_BASE + (if (pause) ICON_SLOT else 0.dp) + (if (watchers) WATCHERS_SLOT else 0.dp) + (if (options) ICON_SLOT else 0.dp)

@Composable
fun OptionsButton(options: List<BarOption>) {
  var open by remember { mutableStateOf(false) }
  Box {
    BarIconButton(LexicoIcons.Settings, "Opciones") { open = true }
    DropdownMenu(open, onDismissRequest = { open = false }) {
      options.forEach { OptionItem(it) { open = false } }
    }
  }
}

@Composable
private fun OptionItem(option: BarOption, close: () -> Unit) {
  val color = if (option.danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
  DropdownMenuItem(text = { Text(option.label, color = color) }, onClick = { close(); option.action() })
}

private val FULL_CHIP_BASE = 290.dp

private val ICON_SLOT = 40.dp

private val WATCHERS_SLOT = 56.dp

@Composable
fun Header(title: String, onBack: (() -> Unit)?, titleLines: Int = 1, chip: Boolean = true, fullChip: Boolean = false, extra: @Composable () -> Unit = {}) {
  val home = LocalHomeButton.current
  BoxWithConstraints(Modifier.fillMaxWidth().height(48.dp)) {
    val compact = maxWidth < if (fullChip || home == null) NARROW_HEADER else WIDE_HEADER
    Row(Modifier.fillMaxSize(), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
      onBack?.let { BarIconButton(LexicoIcons.Back, "Volver", it) }
      BarTitle(title, Modifier.weight(1f).padding(start = 6.dp), titleLines)
      extra()
      if (chip) LocalOnlineChip.current?.invoke(compact)
      home?.invoke()
    }
  }
}

private val WIDE_HEADER = 600.dp

private val NARROW_HEADER = 340.dp

@Composable
fun BarTitle(title: String, modifier: Modifier = Modifier, lines: Int = 1) {
  BasicText(
    title, modifier, maxLines = lines, overflow = TextOverflow.Ellipsis,
    autoSize = TextAutoSize.StepBased(minFontSize = 15.sp, maxFontSize = 21.sp),
    style = TextStyle(fontFamily = Mulish, fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onSurface),
  )
}

@Composable
fun ExitButton(onClick: () -> Unit) = BarTextButton("Salir", onClick)

@Composable
fun ThemeButton(onClick: () -> Unit) = BarIconButton(LexicoIcons.Palette, "Tema", onClick)

@Composable
fun BarIconButton(icon: ImageVector, description: String, onClick: () -> Unit) {
  IconButton(onClick, Modifier.size(40.dp), colors = barIconColors()) { Icon(icon, description, Modifier.size(22.dp)) }
}

@Composable
fun BarTextButton(text: String, onClick: () -> Unit) {
  TextButton(onClick, Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 8.dp)) { Text(text, style = barLabel(), maxLines = 1, softWrap = false) }
}

@Composable
internal fun barIconColors(): IconButtonColors = IconButtonDefaults.iconButtonColors(contentColor = MaterialTheme.colorScheme.primary)

@Composable
fun BarChip(text: String) {
  Text(
    text.uppercase(),
    Modifier.background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50)).padding(horizontal = 10.dp, vertical = 5.dp),
    style = TextStyle(fontFamily = Mulish, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp, letterSpacing = 1.sp,
      color = MaterialTheme.colorScheme.onPrimaryContainer),
  )
}

private fun barLabel(): TextStyle = TextStyle(fontFamily = Mulish, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
