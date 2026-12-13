package com.pranay.stgmanager.ui.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskCompletion
import com.pranay.stgmanager.data.model.TaskTimeChange
import com.pranay.stgmanager.scheduler.TaskTimes
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun MonthlyTaskCalendar(
    selectedDate: LocalDate,
    tasks: List<TaskEntity>,
    completions: List<TaskCompletion>,
    changes: List<TaskTimeChange>,
    onSelect: (LocalDate) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember { mutableStateOf(selectedDate) }
    var month by remember { mutableStateOf(YearMonth.from(selectedDate)) }
    val today = LocalDate.now()
    val doneByDate = remember(completions) { completions.groupBy { it.date } }
    val first = month.atDay(1)
    val offset = first.dayOfWeek.value - 1
    val selectedDone = doneByDate[selected.toString()].orEmpty()
    val doneIds = selectedDone.map { it.taskId }.toSet()
    val scheduled = tasks.filter { it.isScheduledOn(selected) }
        .sortedBy { TaskTimes.time(it, selected, changes) }
    val historyOnly = selectedDone.filter { record -> scheduled.none { it.id == record.taskId } }
    fun moveMonth(delta: Long) {
        month = month.plusMonths(delta)
        selected = month.atDay(minOf(selected.dayOfMonth, month.lengthOfMonth()))
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f),
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Task Calendar", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close calendar") }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { moveMonth(-1) }) { Icon(Icons.Default.KeyboardArrowLeft, "Previous month") }
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)), Modifier.weight(1f), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                    IconButton(onClick = { moveMonth(1) }) { Icon(Icons.Default.KeyboardArrowRight, "Next month") }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { selected = today; month = YearMonth.from(today) }) { Text("Today") }
                }
                Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                            Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    repeat(6) { week ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(7) { day ->
                                val number = week * 7 + day - offset + 1
                                if (number !in 1..month.lengthOfMonth()) {
                                    Spacer(Modifier.weight(1f).height(49.dp))
                                } else {
                                    val date = month.atDay(number)
                                    val done = doneByDate[date.toString()].orEmpty().map { it.taskId }.toSet()
                                    val pending = tasks.count { it.isScheduledOn(date) && it.id !in done }
                                    val chosen = date == selected
                                    val bg = when {
                                        chosen -> MaterialTheme.colorScheme.primaryContainer
                                        date == today -> MaterialTheme.colorScheme.secondaryContainer
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    Surface(Modifier.weight(1f).height(49.dp).clickable { selected = date },
                                        color = bg, shape = RoundedCornerShape(8.dp)) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Text(number.toString(), fontSize = 13.sp, fontWeight = if (chosen) FontWeight.Bold else FontWeight.Normal)
                                            if (done.isNotEmpty() || pending > 0) Text("${done.size}/${pending}", fontSize = 10.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Text("Numbers: completed / remaining tasks", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    Text(selected.format(DateTimeFormatter.ofPattern("EEEE, dd MMM yyyy", Locale.ENGLISH)), fontWeight = FontWeight.Bold)
                    Text("${selectedDone.size} completed | ${scheduled.count { it.id !in doneIds }} ${if (selected.isAfter(today)) "upcoming" else "pending"}", fontSize = 13.sp)
                    if (scheduled.isEmpty() && historyOnly.isEmpty()) Text("No tasks for this date.")
                    scheduled.forEach { task ->
                        val completed = task.id in doneIds
                        CalendarTaskRow(task.title, TimeUtils.formatTime(TaskTimes.time(task, selected, changes)) + " | " + TimeUtils.formatDuration(task.durationMinutes),
                            if (completed) "Completed" else if (selected.isAfter(today)) "Upcoming" else "Pending", completed)
                    }
                    historyOnly.forEach { record ->
                        val title = tasks.firstOrNull { it.id == record.taskId }?.title ?: "Previous task - ${record.category}"
                        CalendarTaskRow(title, TimeUtils.formatDuration(record.durationMinutes), "Completed", true)
                    }
                }
                Button(onClick = { onSelect(selected) }, modifier = Modifier.fillMaxWidth()) { Text("Open Day Schedule") }
            }
        }
    }
}

@Composable
private fun CalendarTaskRow(title: String, detail: String, status: String, completed: Boolean) {
    Card(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(if (completed) Icons.Default.CheckCircle else Icons.Default.Schedule, contentDescription = status,
                tint = if (completed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Medium)
                Text(detail, fontSize = 12.sp)
            }
            Text(status, fontSize = 11.sp)
        }
    }
}