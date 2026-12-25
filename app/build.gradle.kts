plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.android")
 id("org.jetbrains.kotlin.plugin.compose")
}
val keystore: String? = System.getenv("KEYSTORE_FILE")
android {
 namespace = "ir.mali.app"
 compileSdk = 36
 defaultConfig {
  applicationId = "ir.mali.app"
  minSdk = 36
  targetSdk = 36
  versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toInt() ?: 1
  versionName = "1.0"
 }
 signingConfigs {
  if (keystore != null) create("release") {
   storeFile = file(keystore)
   storePassword = System.getenv("KS_PASS")
   keyAlias = "mali"
   keyPassword = System.getenv("KEY_PASS")
  }
 }
 buildTypes { release { signingConfig = signingConfigs.findByName("release") } }
 buildFeatures { compose = true }
 compileOptions {
  sourceCompatibility = JavaVersion.VERSION_17
  targetCompatibility = JavaVersion.VERSION_17
 }
}
kotlin { jvmToolchain(17) }
dependencies {
 implementation(platform("androidx.compose:compose-bom:2025.05.00"))
 implementation("androidx.compose.material3:material3")
 implementation("androidx.activity:activity-compose:1.10.1")
 testImplementation("junit:junit:4.13.2")
}
