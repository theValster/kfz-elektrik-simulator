// Windows-/Desktop-Version. Nutzt dieselbe Logik (core) und dieselbe Oberfläche wie die
// Android-App: die Compose-Dateien aus app/ werden direkt mitkompiliert, nur MainActivity nicht.
import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}

sourceSets["main"].kotlin {
    srcDir("../app/src/main/java")
    exclude("**/MainActivity.kt")
}

dependencies {
    implementation(project(":core"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.11.0")
    // stellt Dispatchers.Main für den Simulationstakt bereit
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
}

compose.desktop {
    application {
        mainClass = "de.kfzdiagnose.desktop.MainKt"
        nativeDistributions {
            // .exe = Installer für Windows, .msi alternativ; auf Linux/macOS: ./gradlew :desktop:run
            targetFormats(TargetFormat.Exe, TargetFormat.Msi)
            packageName = "KFZ-Elektrik-Simulator"
            // Versionsnummer aus version.txt (gleich wie das Release)
            packageVersion = rootProject.file("version.txt").readText().trim()
            description = "Multimeter-Simulator für Starter, Generator und Zündanlage"
            vendor = "KFZ-Elektrik Diagnose"
            windows {
                menuGroup = "KFZ-Elektrik"
                shortcut = true
                dirChooser = true
                perUserInstall = true // Installation ohne Admin-Rechte
            }
        }
    }
}
