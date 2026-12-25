package ir.mali.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class AlarmActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setShowWhenLocked(true)
  setTurnScreenOn(true)
  setContent {
   MaterialTheme(typography = maliTypography()) {
    Surface(Modifier.fillMaxSize()) {
     Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
      Text("مالی", style = MaterialTheme.typography.headlineLarge)
      Spacer(Modifier.height(24.dp))
      Text("یادآوری سررسید قسط", style = MaterialTheme.typography.headlineSmall)
      Text("برای مشاهده جزئیات، قفل گوشی را باز کنید.")
      Spacer(Modifier.height(24.dp))
      Button(onClick = { finish() }) { Text("بستن یادآوری") }
     }
    }
   }
  }
 }
}
