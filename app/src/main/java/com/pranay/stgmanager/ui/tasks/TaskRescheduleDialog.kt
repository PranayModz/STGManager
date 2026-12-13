package com.pranay.stgmanager.ui.tasks

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.repository.TaskTimeRepository
import com.pranay.stgmanager.ui.components.ClockField
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalDate
import kotlinx.coroutines.launch

@Composable
fun TaskRescheduleDialog(taskId: Long, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val context = com.pranay.stgmanager.ui.auth.workspaceContext()
    val repo = remember(context) { TaskTimeRepository(context) }
    val scope = rememberCoroutineScope()
    var task by remember(taskId) { mutableStateOf<TaskEntity?>(null) }
    var time by remember(taskId) { mutableStateOf("09:00") }
    var currentTime by remember(taskId) { mutableStateOf("") }
    var onlyToday by remember(taskId) { mutableStateOf(true) }
    var warnings by remember { mutableStateOf(emptyList<String>()) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    LaunchedEffect(taskId) {
        try {
            val loaded = requireNotNull(repo.task(taskId)) { "Task not found." }
            val today = loaded.isScheduledOn(LocalDate.now())
            onlyToday = today && loaded.type != "One-time"
            currentTime = if (today) repo.todayTime(loaded) else loaded.startTime
            time = currentTime
            task = loaded
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            message = e.message ?: "Unable to load task."
        }
    }
    fun save(accept: Boolean) {
        if (busy || saved) return
        busy = true
        message = ""
        scope.launch {
            try {
                val result = repo.save(taskId, time, onlyToday, accept)
                warnings = result.warnings
                if (result.saved) {
                    saved = true
                    if (result.alarmWarning.isBlank()) onSaved()
                    else message = result.alarmWarning
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                message = e.message ?: "Unable to save time."
            } finally { busy = false }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) { if (saved) onSaved() else onDismiss() } },
        title = { Text("Reschedule Task") },
        text = {
            Column(modifier = Modifier.heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val loaded = task
                if (loaded != null) {
                    Text(loaded.title, style = MaterialTheme.typography.titleMedium)
                    Text("Current time: ${TimeUtils.formatTime(currentTime)}")
                    if (loaded.type != "One-time") {
                        if (loaded.isScheduledOn(LocalDate.now())) {
                            Row {
                                RadioButton(selected = onlyToday, enabled = !busy && !saved, onClick = {
                                    onlyToday = true; time = currentTime; warnings = emptyList(); message = ""
                                })
                                Text("Only Today", modifier = Modifier.padding(top = 12.dp))
                            }
                        }
                        Row {
                            RadioButton(selected = !onlyToday, enabled = !busy && !saved, onClick = {
                                onlyToday = false; time = loaded.startTime; warnings = emptyList(); message = ""
                            })
                            Text("Regular Time", modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                    if (!busy && !saved) ClockField("New Time", time) { time = it; warnings = emptyList(); message = "" }
                    if (warnings.isNotEmpty()) {
                        Text("Time conflict", color = MaterialTheme.colorScheme.error)
                        warnings.take(3).forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                        if (warnings.size > 3) Text("And ${warnings.size - 3} more")
                    }
                } else if (message.isBlank()) CircularProgressIndicator()
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(enabled = !busy && task != null, onClick = {
                if (saved) onSaved() else save(warnings.isNotEmpty())
            }) { Text(if (saved) "Done" else if (warnings.isNotEmpty()) "Save Anyway" else "Save New Time") }
        },
        dismissButton = { if (!saved) TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") } }
    )
}
