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
  Reminders.ensureChannel(this)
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
  if (!getSharedPreferences("reminder_setup", MODE_PRIVATE).getBoolean("introduced", false) || !getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms() || !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) {
   window.decorView.post { showReminderSetup() }
  }
 }
 fun showReminderSetup() {
  val notifications = getSystemService(android.app.NotificationManager::class.java)
  val alarms = getSystemService(android.app.AlarmManager::class.java)
  Reminders.ensureChannel(this)
  val channel = notifications.getNotificationChannel(Reminders.CHANNEL)
  val labels = arrayOf(
   "اعلان‌ها: " + if (notifications.areNotificationsEnabled()) "فعال" else "نیازمند مجوز",
   "آلارم دقیق: " + if (alarms.canScheduleExactAlarms()) "فعال" else "نیازمند مجوز",
   "صدای زنگ، لرزش و اعلان شناور",
   "نمایش اعلان روی صفحه قفل",
   "تنظیمات باتری و اجرای پس‌زمینه",
   "آزمایش صدای اعلان",
   "نمایش تمام‌صفحه روی قفل: " + if (notifications.canUseFullScreenIntent()) "فعال" else "نیازمند مجوز"
  )
  android.app.AlertDialog.Builder(this).setTitle("راه‌اندازی یادآوری مالی").setItems(labels) { _, which ->
   when (which) {
    0 -> if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED && !getSharedPreferences("reminder_setup", MODE_PRIVATE).getBoolean("asked", false)) {
      getSharedPreferences("reminder_setup", MODE_PRIVATE).edit().putBoolean("asked", true).apply()
      requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
    } else openSetting(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
    1 -> openSetting(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + packageName)))
    2 -> openSetting(android.content.Intent(android.provider.Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName).putExtra(android.provider.Settings.EXTRA_CHANNEL_ID, Reminders.CHANNEL))
    3 -> openSetting(android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, packageName))
    4 -> batterySettings()
    6 -> openSetting(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, android.net.Uri.parse("package:" + packageName)))
    5 -> {
     if (notifications.areNotificationsEnabled()) notifications.notify(999, android.app.Notification.Builder(this, Reminders.CHANNEL).setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("آزمایش یادآوری مالی").setContentText("صدای یادآوری اقساط").setAutoCancel(true).build())
     else android.widget.Toast.makeText(this, "ابتدا اعلان‌ها را فعال کنید", android.widget.Toast.LENGTH_LONG).show()
     window.decorView.post { showReminderSetup() }
    }
   }
  }.setPositiveButton("پایان") { _, _ -> getSharedPreferences("reminder_setup", MODE_PRIVATE).edit().putBoolean("introduced", true).apply(); Reminders.schedule(this) }.show()
 }
 fun batterySettings() {
  openSetting(android.content.Intent(android.provider.Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
 }
 fun testAlarm() {
  val manager = getSystemService(android.app.AlarmManager::class.java)
  if (!getSystemService(android.app.NotificationManager::class.java).canUseFullScreenIntent() || !manager.canScheduleExactAlarms() || !getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()) { showReminderSetup(); return }
  val intent = android.content.Intent(this, ReminderReceiver::class.java).setAction("ir.mali.app.TEST")
  val pending = android.app.PendingIntent.getBroadcast(this, 999, intent, android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE)
  manager.setExactAndAllowWhileIdle(android.app.AlarmManager.ELAPSED_REALTIME_WAKEUP, android.os.SystemClock.elapsedRealtime() + 15000L, pending)
  android.widget.Toast.makeText(this, "تا ۱۵ ثانیه دیگر؛ صفحه گوشی را قفل کنید", android.widget.Toast.LENGTH_LONG).show()
 }
 private fun openSetting(intent: android.content.Intent) {
  runCatching { startActivityForResult(intent, 102) }.onFailure { android.widget.Toast.makeText(this, "این تنظیم را از تنظیمات گوشی باز کنید", android.widget.Toast.LENGTH_LONG).show() }
 }
 override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
  super.onActivityResult(requestCode, resultCode, data)
  if (requestCode == 102) { Reminders.schedule(this); window.decorView.post { showReminderSetup() } }
 }
 override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<String>, grantResults: IntArray) {
  super.onRequestPermissionsResult(requestCode, permissions, grantResults)
  if (requestCode == 101) { Reminders.schedule(this); window.decorView.post { showReminderSetup() } }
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
