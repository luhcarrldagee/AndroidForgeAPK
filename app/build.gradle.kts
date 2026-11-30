plugins {
 id("com.android.application")
 id("org.jetbrains.kotlin.plugin.compose")
}
kotlin {
 compilerOptions {
  jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
 }
}
android {
 namespace = "com.flasherx.studio"
 compileSdk = 37
 defaultConfig { applicationId = "com.flasherx.studio"; minSdk = 26; targetSdk = 35; versionCode = 1; versionName = "1.0.0-beta01" }
 buildFeatures { compose = true }
 packaging {
  resources {
   excludes += setOf("META-INF/LICENSE.md", "META-INF/NOTICE.md")
  }
 }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }

}
dependencies {
 implementation(platform("androidx.compose:compose-bom:2024.12.01"))
 implementation("androidx.activity:activity-compose:1.10.0")
 implementation("androidx.compose.ui:ui")
 implementation("androidx.compose.ui:ui-tooling-preview")
 implementation("androidx.compose.material3:material3")
 implementation("androidx.compose.material:material-icons-extended")
 implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
 implementation("com.flyfishxu:kadb:2.1.5")
 debugImplementation("androidx.compose.ui:ui-tooling")
}
