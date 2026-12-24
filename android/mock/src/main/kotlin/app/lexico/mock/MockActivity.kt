package app.lexico.mock

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MockActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    val start = intent.getStringExtra("screen").orEmpty()
    val variant = intent.getStringExtra("variant").orEmpty()
    setContent { MockApp(start, variant) }
  }
}
