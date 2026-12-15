// Reine Kotlin-Logik ohne Android-Abhängigkeit: Stromkreis-Simulation, virtuelles Multimeter,
// Prüfablauf, Bewertung, CSV. Läuft auf der JVM und ist ohne Handy testbar (./gradlew :core:test).
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
}
