package de.kfzdiagnose.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.content.FileProvider
import de.kfzdiagnose.app.ui.AppRoot
import java.io.File

class MainActivity : ComponentActivity() {
    private val vm: SimViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot(vm, ::shareCsv) }
    }

    /** CSV in den Cache schreiben und über den Teilen-Dialog anbieten (Mail, Drive, …). */
    private fun shareCsv(fileName: String, content: String) {
        val dir = File(cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, fileName)
        // BOM, damit Excel die Umlaute richtig erkennt
        file.writeText("﻿" + content, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(this, "$packageName.files", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/csv"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(send, "Messung teilen"))
    }
}
