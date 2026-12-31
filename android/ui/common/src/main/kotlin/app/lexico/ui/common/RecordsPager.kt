package app.lexico.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TURN_MS = 5000L

@Composable
internal fun RecordsPager(pages: List<RecordPage>, content: @Composable (RecordPage) -> Unit) {
  val pager = rememberPagerState { pages.size }
  val scope = rememberCoroutineScope()
  var rotating by remember { mutableStateOf(pages.size > 1) }
  LaunchedEffect(rotating) { if (rotating) pager.rotate(pages) }
  LaunchedEffect(pager) { pager.interactionSource.interactions.collect { if (it is DragInteraction.Start) rotating = false } }
  Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
    if (pages.size > 1) PeriodTabs(pages, pager.targetPage) { rotating = false; scope.launch { pager.animateScrollToPage(it) } }
    HorizontalPager(
      pager, Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
      beyondViewportPageCount = pages.size, pageSpacing = 8.dp, verticalAlignment = Alignment.Top,
    ) { content(pages[it]) }
  }
}

private suspend fun PagerState.rotate(pages: List<RecordPage>) {
  while (true) {
    delay(TURN_MS)
    animateScrollToPage(nextPage(pages.map { it.isEmpty }, currentPage))
  }
}

internal fun nextPage(empty: List<Boolean>, current: Int): Int =
  (1..empty.size).map { (current + it) % empty.size }.firstOrNull { !empty[it] } ?: current

@Composable
private fun PeriodTabs(pages: List<RecordPage>, selected: Int, choose: (Int) -> Unit) {
  Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    pages.forEachIndexed { i, page -> PeriodTab(page.label, i == selected) { choose(i) } }
  }
}

@Composable
private fun RowScope.PeriodTab(label: String, selected: Boolean, choose: () -> Unit) {
  val colors = MaterialTheme.colorScheme
  Box(
    Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(12.dp))
      .background(if (selected) colors.primary else colors.surfaceVariant)
      .selectable(selected, role = Role.Tab, onClick = choose),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      label, fontSize = 11.sp, lineHeight = 16.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
      color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
    )
  }
}
