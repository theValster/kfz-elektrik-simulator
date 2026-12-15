plugins {
    // AGP 9 bringt Kotlin-Unterstützung eingebaut mit, daher kein "kotlin-android"-Plugin.
    id("com.android.application") version "9.5.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.kotlin.jvm") version "2.5.0" apply false
    // Compose Multiplatform für die Windows-Version (desktop/)
    id("org.jetbrains.compose") version "1.13.0" apply false
}
