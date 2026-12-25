package ir.mali.app
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  Store.load(this)
  if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
   requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
  }
  Reminders.schedule(this)
  setContent { MaterialTheme { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("مالی") } } }
 }
}
