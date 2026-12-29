pluginManagement {
    repositories { mavenCentral(); gradlePluginPortal(); google { content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("com\\.google.*"); includeGroupByRegex("androidx.*") } } }
    plugins {
        id("com.android.application") version "8.13.0"
        id("org.jetbrains.kotlin.android") version "2.2.21"
        id("org.jetbrains.kotlin.jvm") version "2.2.21"
    }
}
dependencyResolutionManagement { repositories { mavenCentral(); google { content { includeGroupByRegex("com\\.android.*"); includeGroupByRegex("com\\.google.*"); includeGroupByRegex("androidx.*") } } } }
rootProject.name = "hearthstone-voice"
include(":core")
// The Android part needs the Android SDK; -PcoreOnly runs just the logic tests.
if (!providers.gradleProperty("coreOnly").isPresent) { include(":app"); include(":fakegame") }
