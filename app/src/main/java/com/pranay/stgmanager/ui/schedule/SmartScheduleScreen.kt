package com.pranay.stgmanager.ui.schedule

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pranay.stgmanager.viewmodel.TaskViewModel
import com.pranay.stgmanager.scheduler.SmartScheduler
import com.pranay.stgmanager.data.repository.SchedulePreferences
import com.pranay.stgmanager.ui.components.CalendarField
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalDate

@Composable
fun SmartScheduleScreen(
    onManageTasks: () -> Unit,
    vm: TaskViewModel = com.pranay.stgmanager.ui.auth.workspaceTaskViewModel()
) {

    val tasks by vm.tasks.collectAsStateWithLifecycle()

    val completions by vm.completions
        .collectAsStateWithLifecycle()

    val timeChanges by vm.timeChanges.collectAsStateWithLifecycle()
    val focusSession by vm.focusSession.collectAsStateWithLifecycle()
    val context = com.pranay.stgmanager.ui.auth.workspaceContext()

    val prefs = remember(context) {
        SchedulePreferences(context)
    }

    val settings by prefs.settings.collectAsState(
        initial = null
    )

    var dateText by rememberSaveable {
        mutableStateOf(LocalDate.now().toString())
    }

    val date = LocalDate.parse(dateText)
    // STG_MONTHLY_CALENDAR_V1
    var showMonthCalendar by remember { mutableStateOf(false) }
    if (showMonthCalendar) {
        MonthlyTaskCalendar(
            selectedDate = date,
            tasks = tasks,
            completions = completions,
            changes = timeChanges,
            onSelect = { dateText = it.toString(); showMonthCalendar = false },
            onDismiss = { showMonthCalendar = false }
        )
    }

    val scheduledTasks = tasks.filter {
        it.isScheduledOn(date)
    }.sortedBy { com.pranay.stgmanager.scheduler.TaskTimes.time(it, date, timeChanges) }

    val completedIds = completions.filter {
        it.date == dateText
    }.map { it.taskId }.toSet()

    val completedCount = scheduledTasks.count {
        it.id in completedIds
    }

    val conflictMap = remember(
        tasks, date, settings, timeChanges
    ) {

        val currentSettings = settings

        if (currentSettings == null) {
            emptyMap<Long, List<String>>()
        } else {

            val datedTasks = (-1L..1L).flatMap { offset ->
                val day = date.plusDays(offset)
                tasks.filter { it.isScheduledOn(day) }.map { task ->
                    task.copy(type = "One-time", scheduledDate = day.toString(),
                        startTime = com.pranay.stgmanager.scheduler.TaskTimes.time(task, day, timeChanges))
                }
            }
            scheduledTasks.associate { task ->

                task.id to SmartScheduler.conflicts(
                    date = date,
                    startTime = com.pranay.stgmanager.scheduler.TaskTimes.time(task, date, timeChanges),
                    duration = task.durationMinutes,
                    tasks = datedTasks,
                    sleep = currentSettings,
                    excludeId = task.id
                )
            }
        }
    }

    val conflictCount = conflictMap.values.count {
        it.isNotEmpty()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {

        item {

            Text(
                "Smart Schedule",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(6.dp))

            OutlinedButton(
                onClick = { showMonthCalendar = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.DateRange, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Monthly Calendar")
            }

            Text(
                "Take control of your time.",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                IconButton(
                    onClick = {
                        dateText = date.minusDays(1).toString()
                    }
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowLeft,
                        "Previous day"
                    )
                }

                Box(Modifier.weight(1f)) {

                    CalendarField(
                        "Schedule date",
                        dateText
                    ) {
                        dateText = it
                    }
                }

                IconButton(
                    onClick = {
                        dateText = date.plusDays(1).toString()
                    }
                ) {
                    Icon(
                        Icons.Default.KeyboardArrowRight,
                        "Next day"
                    )
                }
            }

            TextButton(
                onClick = {
                    dateText = LocalDate.now().toString()
                }
            ) {
                Text("Go to Today")
            }
        }

        item {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {

                Column(
                    Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Text(
                        "Daily Overview",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )

                    Text(
                        "${scheduledTasks.size} planned | " +
                        "$completedCount completed"
                    )

                    Text(
                        "Planned time: " +
                        TimeUtils.formatDuration(
                            scheduledTasks.sumOf {
                                it.durationMinutes
                            }
                        )
                    )

                    LinearProgressIndicator(
                        progress = {
                            completedCount.toFloat() /
                                scheduledTasks.size.coerceAtLeast(1)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        when {
                            settings == null ->
                                "Checking schedule..."
                            conflictCount == 0 ->
                                "No schedule conflicts found"
                            else ->
                                "$conflictCount tasks have conflicts"
                        },
                        color = if (conflictCount == 0)
                            com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF34D399), Color(0xFF047857))
                        else com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E))
                    )
                }
            }
        }

        item {

            settings?.let { sleep ->

                if (sleep.enabled) {

                    Card(
                        modifier = Modifier.fillMaxWidth()
                    ) {

                        Row(
                            Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Icon(
                                Icons.Default.Bedtime,
                                null,
                                tint = MaterialTheme.colorScheme.primary
                            )

                            Spacer(Modifier.width(12.dp))

                            Column {

                                Text(
                                    "Protected Sleep Window",
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    TimeUtils.formatTime(
                                        sleep.sleepTime
                                    ) + " - " +
                                    TimeUtils.formatTime(
                                        sleep.wakeTime
                                    ),
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        item {

            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {

                Text(
                    "Your Timeline",
                    modifier = Modifier.weight(1f),
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                TextButton(onClick = onManageTasks) {
                    Text("Manage")
                }
            }
        }

        if (scheduledTasks.isEmpty()) {

            item {

                Card(Modifier.fillMaxWidth()) {

                    Column(
                        Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {

                        Icon(
                            Icons.Default.EventAvailable,
                            null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp)
                        )

                        Text("No tasks scheduled for this date")

                        Button(onClick = onManageTasks) {
                            Text("Manage Tasks")
                        }
                    }
                }
            }
        }

        items(
            scheduledTasks,
            key = { it.id }
        ) { task ->

            val done = task.id in completedIds
            val effectiveTime = com.pranay.stgmanager.scheduler.TaskTimes.time(task, date, timeChanges)

            val warnings =
                conflictMap[task.id].orEmpty()

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {

                Column(
                    Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {

                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        Checkbox(
                            checked = done,
                            onCheckedChange = {
                                vm.setCompleted(task, it, date)
                            },
                            enabled = date == LocalDate.now() && focusSession?.taskId != task.id
                        )

                        Column(Modifier.weight(1f)) {

                            Text(
                                task.title,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )

                            Text(
                                "${task.category} | ${task.priority}",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    HorizontalDivider()

                    Text(
                        TimeUtils.formatTime(effectiveTime) +
                            " - " +
                            TimeUtils.formatEndTime(
                                effectiveTime,
                                task.durationMinutes
                            ),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        TimeUtils.formatDuration(
                            task.durationMinutes
                        )
                    )

                    Text(
                        if (done) "Completed"
                        else if (date.isAfter(LocalDate.now()))
                            "Scheduled"
                        else "Pending",
                        color = if (done)
                            com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF34D399), Color(0xFF047857))
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    warnings.forEach { warning ->

                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Icon(
                                Icons.Default.Warning,
                                null,
                                tint = com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E)),
                                modifier = Modifier.size(18.dp)
                            )

                            Spacer(Modifier.width(8.dp))

                            Text(
                                warning,
                                color = com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E)),
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
