package ir.mali.app

import android.os.Bundle
import android.app.KeyguardManager
import android.hardware.biometrics.BiometricPrompt
import android.hardware.biometrics.BiometricManager
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
 private val unlocked = mutableStateOf(false)
 private val enabled = mutableStateOf(false)
 private var promptActive = false
 private var backgroundAt = 0L
 private var cancellation: CancellationSignal? = null
 private val prefs by lazy { getSharedPreferences("security", MODE_PRIVATE) }
 private val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
  enabled.value = prefs.getBoolean("lock", false)
  unlocked.value = !enabled.value
  Store.load(this)
  if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
   requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
  }
  Reminders.schedule(this)
  setContent {
   if (unlocked.value) FinanceScreen()
   else MaterialTheme {
    Column(Modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
     Text("مالی", style = MaterialTheme.typography.headlineLarge)
     Text("برای مشاهده اطلاعات مالی احراز هویت کنید")
     Button(onClick = { authenticate() }) { Text("باز کردن قفل") }
    }
   }
  }
 }
 override fun onStart() {
  super.onStart()
  enabled.value = prefs.getBoolean("lock", false)
  if (!enabled.value) unlocked.value = true
  else if (backgroundAt > 0 && android.os.SystemClock.elapsedRealtime() - backgroundAt >= 30000) unlocked.value = false
 }
 override fun onStop() {
  super.onStop()
  if (!promptActive) backgroundAt = android.os.SystemClock.elapsedRealtime()
 }
 private fun authenticate() {
  if (promptActive) return
  val manager = getSystemService(BiometricManager::class.java)
  if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
   android.widget.Toast.makeText(this, "قفل صفحه گوشی را فعال کنید", android.widget.Toast.LENGTH_LONG).show()
   return
  }
  promptActive = true
  cancellation = CancellationSignal()
  BiometricPrompt.Builder(this).setTitle("ورود به مالی").setSubtitle("اثر انگشت یا رمز قفل گوشی").setAllowedAuthenticators(authenticators).build().authenticate(cancellation!!, mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
   override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { promptActive = false; unlocked.value = true; backgroundAt = 0 }
   override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { promptActive = false }
  })
 }
 override fun onDestroy() { cancellation?.cancel(); super.onDestroy() }
}
