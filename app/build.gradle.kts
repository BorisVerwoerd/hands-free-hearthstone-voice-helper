import java.util.Properties

plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "voice.app"
    compileSdk = 36
    defaultConfig {
        applicationId = "voice.handsfree.hearthstone"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
    // One fixed key, so a new version installs over the old one and keeps your settings.
    // The key and its passwords stay out of git; without them the build uses this machine's debug key.
    val secrets = rootProject.file("signing.properties")
    val personal = if (secrets.exists()) signingConfigs.create("personal") {
        val p = Properties().apply { secrets.inputStream().use(::load) }
        storeFile = rootProject.file("personal.keystore"); keyAlias = "app"
        storePassword = p.getProperty("storePassword"); keyPassword = p.getProperty("keyPassword")
    } else signingConfigs.getByName("debug")
    buildTypes {
        debug { ndk { abiFilters += "x86_64" }; signingConfig = personal }
        release { signingConfig = personal }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    androidResources { noCompress += listOf("fst", "mdl", "int", "conf") }
}
kotlin { compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) } }
dependencies {
    implementation(project(":core"))
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
}
