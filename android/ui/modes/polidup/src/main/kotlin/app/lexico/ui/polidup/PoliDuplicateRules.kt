package app.lexico.ui.polidup

import androidx.compose.runtime.Composable
import app.lexico.ui.common.RulesDialog
import app.lexico.ui.common.RulesSection

@Composable
fun PoliDuplicateRulesDialog(close: () -> Unit) = RulesDialog("PoliDupli", POLI_RULES, close)

private val POLI_RULES = listOf(
  RulesSection("Una duplicada donde en cada ronda te enfrentas a un tablero diferente."),
)
