package app.lexico.ui.common

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val PACE = "24 h por jugada"

private val TOUR_RULES = listOf(
  RulesSection("Todos contra todos, ida y vuelta. De 4 a $TOUR_MAX jugadores.", "Formato"),
  RulesSection("2 semanas desde que entra el cuarto jugador. Termina antes si se juegan todas las partidas.", "Duración"),
  RulesSection(
    "Abierta hasta los 3 días y medio, hasta que haya $TOUR_MAX jugadores o hasta que alguien termine sus partidas. " +
      "Después de empezar no se puede salir.",
    "Inscripción",
  ),
  RulesSection("Para inscribirte debes tener 21 partidas o menos sin terminar.", "Límite"),
  RulesSection("24 horas por jugada. Si se agotan, pierdes el turno; dos veces seguidas, pierdes la partida.", "Tiempo"),
  RulesSection("Pierdes el turno.", "Jugada inválida"),
  RulesSection("Las partidas sin acabar las gana quien vaya delante; si van iguales, tablas.", "Al terminar el plazo"),
  RulesSection("Victoria 1, tablas ½, derrota 0.", "Puntos"),
  RulesSection("Duelo directo, Sonneborn-Berger (SB) y diferencia de puntos (Dif).", "Desempate"),
)

@Composable
internal fun TourRulesButton() {
  var reading by remember { mutableStateOf(false) }
  TextButton(onClick = { reading = true }, Modifier.height(36.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
    Text("Reglas", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
  }
  if (reading) RulesDialog("Reglas del torneo", TOUR_RULES) { reading = false }
}

@Composable
internal fun TourScheduleLine(t: TourItem) {
  if (t.ended) return
  Text(scheduleText(t), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal fun scheduleText(t: TourItem): String {
  if (t.endsAt == 0L) return "$PACE · dura 2 semanas"
  val signUp = if (t.open) " · inscripción hasta el ${day(t.closesAt)}" else ""
  return "$PACE$signUp · termina el ${day(t.endsAt)}"
}

private fun day(ms: Long): String = SimpleDateFormat("d MMM", Locale("es")).format(Date(ms)).replace(".", "")
