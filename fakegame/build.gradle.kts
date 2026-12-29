// Test stand-in with Hearthstone's package name. Logs touches. Never install on a phone that has the real game.
plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "fake"; compileSdk = 36
    defaultConfig { applicationId = "com.blizzard.wtcg.hearthstone"; minSdk = 26; targetSdk = 35 }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
