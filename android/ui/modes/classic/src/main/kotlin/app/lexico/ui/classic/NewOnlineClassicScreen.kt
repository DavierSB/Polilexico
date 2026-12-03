package app.lexico.ui.classic

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.lexico.ui.common.ChallengeModeSelector
import app.lexico.ui.common.ChoiceOptions
import app.lexico.ui.common.DEADLINES
import app.lexico.ui.common.DEADLINE_INFO
import app.lexico.ui.common.DEFAULT_DEADLINE
import app.lexico.ui.common.Durations
import app.lexico.ui.common.FitColumn
import app.lexico.ui.common.Header
import app.lexico.ui.common.SectionTitle
import app.lexico.ui.common.TimeField
import app.lexico.ui.common.TwoOptions
import app.lexico.ui.common.deadlineLabel

fun interface OnlineClassicCreate {
  fun create(timeMs: Long, overtimeMs: Long, single: Boolean, timed: Boolean, deadlineMs: Long)
}

@Composable
fun NewOnlineClassicScreen(title: String, action: String, onBack: () -> Unit, onCreate: OnlineClassicCreate) {
  val form = remember { ClassicForm().apply { timed = true } }
  var deadline by remember { mutableLongStateOf(DEFAULT_DEADLINE) }
  val time = Durations.parse(form.time)?.takeIf { it > 0 }
  val overtime = Durations.parse(form.overtime)
  val valid = !form.timed || (time != null && overtime != null)
  FitColumn(10.dp) {
    Header(title, onBack)
    ChallengeModeSelector(form.single, { form.single = it }, singleHint = ONLINE_SINGLE_HINT)
    OnlineTimeSection(form, deadline) { deadline = it }
    Button(modifier = Modifier.fillMaxWidth(), enabled = valid, onClick = { onCreate.create(time ?: 0, overtime ?: 0, form.single, form.timed, deadline) }) {
      Text(action)
    }
  }
}

@Composable
private fun OnlineTimeSection(form: ClassicForm, deadline: Long, onDeadline: (Long) -> Unit) {
  SectionTitle("Tiempo", info = if (form.timed) TIME_INFO else DEADLINE_INFO)
  TwoOptions("Con tiempo", "Correspondencia", !form.timed) { form.timed = !it }
  if (!form.timed) return DeadlineOptions(deadline, onDeadline)
  TimeField(form.time, { form.time = it }, "Tiempo por jugador")
  TimeField(form.overtime, { form.overtime = it }, "Tiempo de descuento")
}

@Composable
private fun DeadlineOptions(deadline: Long, onDeadline: (Long) -> Unit) {
  SectionTitle("Plazo por jugada")
  ChoiceOptions(DEADLINES.map(::deadlineLabel), DEADLINES.indexOf(deadline)) { onDeadline(DEADLINES[it]) }
}

private const val ONLINE_SINGLE_HINT = "una jugada inválida cuenta, salvo que el rival la reclame antes de jugar. Reclamar no tiene castigo."
