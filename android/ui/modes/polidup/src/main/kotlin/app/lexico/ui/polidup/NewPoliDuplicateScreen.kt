package app.lexico.ui.polidup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lexico.ui.common.Durations
import app.lexico.ui.common.Header
import app.lexico.ui.common.RecordCard
import app.lexico.ui.common.RulesButton
import app.lexico.ui.common.SectionTitle
import app.lexico.ui.common.StartButton
import app.lexico.ui.common.Stepper
import app.lexico.ui.common.TimeField
import app.lexico.ui.duplicate.DEFAULT_TURN_MS
import app.lexico.ui.duplicate.DuplicateConfig
import app.lexico.ui.duplicate.PlayCheck
import app.lexico.ui.duplicate.PlayCheckSelector
import app.lexico.ui.duplicate.efficiencyText

const val DEFAULT_POLI_ROUNDS = 10

@Composable
fun NewPoliDuplicateScreen(onBack: () -> Unit, recordFor: (DuplicateConfig) -> Int, onStart: (DuplicateConfig) -> Unit) {
  var rules by remember { mutableStateOf(false) }
  Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Header("PoliDupli", onBack)
    PoliForm(recordFor, onStart) { rules = true }
  }
  if (rules) PoliDuplicateRulesDialog { rules = false }
}

@Composable
private fun ColumnScope.PoliForm(recordFor: (DuplicateConfig) -> Int, onStart: (DuplicateConfig) -> Unit, onRules: () -> Unit) {
  var check by remember { mutableStateOf(PlayCheck.SINGLE) }
  var turn by remember { mutableStateOf(Durations.format(DEFAULT_TURN_MS)) }
  var rounds by remember { mutableIntStateOf(DEFAULT_POLI_ROUNDS) }
  val config = Durations.parse(turn)?.takeIf { it > 0 }?.let { DuplicateConfig(check, it, rounds) }
  Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
    RulesButton(onRules)
    SectionTitle("Rondas")
    Stepper(rounds, ROUNDS) { rounds = it }
    PlayCheckSelector(check) { check = it }
    SectionTitle("Tiempo", info = "Si no juegas a tiempo, 0 puntos esa ronda.")
    TimeField(turn, { turn = it }, "Tiempo por ronda")
    config?.let { RecordLine(recordFor(it)) }
  }
  StartButton(enabled = config != null) { config?.let(onStart) }
}

@Composable
private fun RecordLine(best: Int) {
  RecordCard(efficiencyText(best).takeIf { best > 0 })
}

private val ROUNDS = 1..40
