package de.kfzdiagnose.desktop

import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import de.kfzdiagnose.app.SimViewModel
import de.kfzdiagnose.app.ui.AppRoot
import java.awt.FileDialog
import java.awt.Frame
import java.io.File

fun main() = application {
    val vm = remember { SimViewModel() }
    Window(
        onCloseRequest = ::exitApplication,
        title = "KFZ-Elektrik Simulator",
        state = rememberWindowState(width = 1400.dp, height = 880.dp),
    ) {
        AppRoot(vm) { name, content -> saveCsv(window, name, content) }
    }
}

/** Speichern-Dialog statt Teilen wie auf Android. BOM, damit Excel die Umlaute erkennt. */
private fun saveCsv(owner: Frame, fileName: String, content: String) {
    val dialog = FileDialog(owner, "Messung speichern", FileDialog.SAVE).apply { file = fileName; isVisible = true }
    val dir = dialog.directory ?: return
    val name = dialog.file ?: return
    File(dir, name).writeText("﻿" + content, Charsets.UTF_8)
}
