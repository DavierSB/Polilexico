package app.lexico.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp

const val SUPPORT_EMAIL = "polilexico@gmail.com"
const val SUPPORT_PHONE = "+53 55722267"

@Composable
fun ForgotPasswordButton() {
  var open by remember { mutableStateOf(false) }
  TextButton(onClick = { open = true }, Modifier.fillMaxWidth()) { Text("¿Olvidaste tu contraseña?") }
  if (open) ForgotPasswordDialog { open = false }
}

@Composable
private fun ForgotPasswordDialog(onClose: () -> Unit) {
  val uri = LocalUriHandler.current
  AlertDialog(
    onDismissRequest = onClose, title = { Text("¿Olvidaste tu contraseña?") },
    confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Escribe tu usuario y país a:")
        TextButton(onClick = { uri.openUri("mailto:$SUPPORT_EMAIL") }) { Text("✉  $SUPPORT_EMAIL", fontWeight = FontWeight.Bold) }
        TextButton(onClick = { uri.openUri("https://wa.me/${SUPPORT_PHONE.filter(Char::isDigit)}") }) {
          Text("☎  WhatsApp $SUPPORT_PHONE", fontWeight = FontWeight.Bold)
        }
      }
    },
  )
}

@Composable
fun DeleteAccountButton(onDelete: (password: String, done: (error: String?) -> Unit) -> Unit) {
  var open by remember { mutableStateOf(false) }
  TextButton(onClick = { open = true }, Modifier.fillMaxWidth()) { Text("Borrar la cuenta", color = MaterialTheme.colorScheme.error) }
  if (open) DeleteAccountDialog(onDelete) { open = false }
}

@Composable
private fun DeleteAccountDialog(onDelete: (String, (String?) -> Unit) -> Unit, onClose: () -> Unit) {
  var password by remember { mutableStateOf("") }
  var busy by remember { mutableStateOf(false) }
  var error by remember { mutableStateOf<String?>(null) }
  val confirm = { busy = true; error = null; onDelete(password) { busy = false; error = it } }
  AlertDialog(
    onDismissRequest = { if (!busy) onClose() }, title = { Text("¿Seguro que quieres borrar la cuenta?") },
    confirmButton = { DeleteButton(busy, password.length >= 6, confirm) },
    dismissButton = { TextButton(onClick = onClose, enabled = !busy) { Text("Cancelar") } },
    text = { DeleteAccountText(password, error) { password = it } },
  )
}

@Composable
private fun DeleteAccountText(password: String, error: String?, onChange: (String) -> Unit) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text("Se borran perfil, foto y estadísticas. Las partidas pendientes se pierden.")
    OutlinedTextField(
      password, onChange, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Contraseña") },
      visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
  }
}

@Composable
private fun DeleteButton(busy: Boolean, valid: Boolean, onClick: () -> Unit) {
  val colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
  Button(onClick = onClick, enabled = valid && !busy, colors = colors) {
    if (busy) CircularProgressIndicator(strokeWidth = 2.dp) else Text("Borrar")
  }
}
