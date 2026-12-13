package com.pranay.stgmanager.ui.settings

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.pranay.stgmanager.data.backup.BackupData
import com.pranay.stgmanager.data.backup.LocalBackup
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun BackupRestoreCard() {
    val context = LocalContext.current
    val dataContext = com.pranay.stgmanager.ui.auth.workspaceContext()
    val backup = remember(dataContext) { LocalBackup(dataContext) }
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<BackupData?>(null) }
    var restored by remember { mutableStateOf(false) }

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try {
                    backup.create(uri)
                    message = "Backup saved successfully. Keep this file somewhere safe."
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    message = e.message ?: "Unable to create backup."
                } finally { busy = false }
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            busy = true
            scope.launch {
                try { preview = backup.read(uri) }
                catch (e: Exception) {
                    if (e is CancellationException) throw e
                    message = "Cannot read backup: " + (e.message ?: "Invalid file")
                } finally { busy = false }
            }
        }
    }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Backup & Restore", style = MaterialTheme.typography.titleLarge)
            Text("Save your tasks, progress, settings and custom alarm sound in one file.")
            Text("Finish or cancel any active task first. Backup files are not encrypted.",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = {
                message = ""
                create.launch("STGManager_Backup.zip")
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Create Backup") }
            OutlinedButton(onClick = {
                message = ""
                open.launch(arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text("Restore Backup") }
            if (message.isNotBlank()) Text(message)
        }
    }
    preview?.let { data ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text("Restore Backup?") },
            text = { Text("This will replace your current tasks, progress and settings with ${data.tasks.count { !it.archived }} tasks and ${data.completions.size} completion records from this file. Old snoozes will be cleared. Create a separate backup of your current data first if needed.") },
            confirmButton = {
                TextButton(onClick = {
                    preview = null
                    busy = true
                    scope.launch {
                        try { message = backup.restore(data); restored = true }
                        catch (e: Exception) {
                            if (e is CancellationException) throw e
                            message = e.message ?: "Restore failed."
                        } finally { busy = false }
                    }
                }) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { preview = null }) { Text("Cancel") } }
        )
    }
    if (busy) AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Working...") },
        text = { Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { CircularProgressIndicator(); Text("Keep the app open.") } },
        confirmButton = {}
    )
    if (restored) AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text("Restore complete") },
        text = { Text(message) },
        confirmButton = { TextButton(onClick = {
            restored = false
            (context as? Activity)?.recreate()
        }) { Text("Done") } }
    )
}
