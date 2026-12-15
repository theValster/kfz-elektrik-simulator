# KFZ-Elektrik Simulator (Android und Windows)

Lern-App: Du misst mit einem **virtuellen Multimeter** an **virtuellen Stromkreisen**.
Kein echtes Messgerät, kein Bluetooth, kein Auto nötig.

## Stromkreise
| Kreis | Fehlerbilder | Prüfschritte |
|---|---|---|
| Starterstromkreis | Batterie schwach, Masseband korrodiert, Polklemme + oxidiert, Starter schwergängig, Kl. 50/Zündschloss defekt | Ruhespannung, Einbruch beim Starten, Spannungsfall Plus, Spannungsfall Masse, Ansteuerung Kl. 50, Startstrom |
| Generator / Ladestromkreis | Regler (Überladung), lädt nicht, Diode defekt, Riemen rutscht, Ladeleitung, Generatormasse | Ruhespannung, Ladespannung Leerlauf, unter Last, Spannungsfall Ladeleitung, Generatormasse, Welligkeit (V~) |
| Zündanlage (Transistor-Spulenzündung) | Stecker Kl. 15 korrodiert, Primär unterbrochen, Sekundär unterbrochen, Windungsschluss, Masse Zündmodul | Kl. 15, Kl. 1, Spannungsfall Leitung 15, Masse Zündmodul, Primär- und Sekundärwiderstand |

## Modi
- **Freies Messen**: Fehlerbild selbst einstellen, beliebig messen, Aufzeichnung als CSV teilen.
- **Geführte Prüfung**: Schritt für Schritt mit Aufbau-Check, Aufzeichnung, Bewertung gegen Sollwerte, Protokoll als CSV.
  Optional mit verstecktem Zufallsfehler.
- **Fehlersuche**: Zufälliger Fehler plus Kundenbeschwerde, du misst und gibst über „Diagnose abgeben“ auf einer eigenen Seite deine Diagnose ab.

Layout: für Tablet und PC im Querformat, alles auf einem Bildschirm.

Design: System, Hell oder Dunkel (Dark Mode), umschaltbar auf dem Startbildschirm.

## Schaltzeichen und Prüfablaufplan
- Die Schaltbilder nutzen Schaltzeichen nach DIN EN 60617 (Batterie, Starter mit Magnetschalter, Generator,
  Zündspule, Zündkerze, Leuchte, Verbraucher, Schalter) und Klemmenbezeichnungen nach DIN 72552 (30, 31, 15, 50, 1, 4, B+, D+).
  Die Seite „Schaltzeichen“ erklärt alle Zeichen und Klemmen.
- Die geführte Prüfung folgt einem Prüfablaufplan mit Entscheidungen „i. O.?“: ja → nächster Schritt, nein → Diagnose.
  Die Seite „Prüfablaufplan“ zeigt den Plan als Grafik mit dem bisher gegangenen Weg.

## Bedienung
- Werkzeug wählen (rote Spitze, schwarze Spitze, Stromzange), dann im Schaltbild auf einen Messpunkt bzw. orangen Zangenpunkt tippen.
- Drehschalter am Multimeter antippen: OFF, V⎓, V~, Ω, A⎓ (Zange). Tasten MIN/MAX und HOLD.
- Zündschlüssel: Aus, Zündung, START gedrückt halten. Beim Generator und der Zündanlage springt der Motor an, dann gibt es den Drehzahlregler.
- Ohm nur bei abgeklemmter Batterie (sonst "Err", wie in echt). Kl. 4 der Zündspule bei laufendem Motor antasten gibt eine Hochspannungswarnung.

## Aufbau des Codes
- `core/` reine Kotlin-Logik ohne Android: Stromkreis-Modelle (`circuit/`), virtuelles Multimeter (`meter/`),
  Prüfabläufe und Bewertung (`procedure/`), Simulation (`sim/`), CSV (`export/`).
  Neuer Stromkreis = neue Klasse, die `VirtualCircuit` implementiert, plus Eintrag in `Circuits.all`.
- `app/` Oberfläche mit Jetpack Compose (Android).
- `desktop/` Windows-Version: kompiliert dieselben Oberflächen-Dateien aus `app/` mit Compose Multiplatform.

## Bauen
**Android:** Ordner in Android Studio öffnen (AGP 9.5, Gradle 9.6, JDK 17+), Gradle-Sync abwarten, ▶ Run.

**Windows (.exe):** JDK 17 oder neuer installieren, dann im Projektordner
- `gradlew.bat :desktop:run` startet die App direkt,
- `gradlew.bat :desktop:packageExe` baut den Installer nach `desktop/build/compose/binaries/main/exe/`.
Ein .exe lässt sich nur unter Windows bauen. Liegt das Projekt auf GitHub, baut `.github/workflows/build.yml`
die .exe und die Android-APK bei jedem Push automatisch.

**Tests der Logik:** `./gradlew :core:test`

## Annahmen
- Sollwerte sind gängige Werkstatt-Richtwerte für 12-V-Pkw bei ca. 20 °C. Im echten Auto gelten die Herstellerangaben.
- Die Stromkreise sind vereinfachte Ersatzschaltbilder (Widerstände, Batterie mit Innenwiderstand, geregelter Generator),
  gut genug zum Üben, aber keine exakte Physik.
- Versionen von AndroidX-Bibliotheken (core-ktx 1.16, activity-compose 1.10.1, lifecycle 2.9.1) sind bewusst ältere stabile Stände;
  Android Studio schlägt ggf. Updates vor.
