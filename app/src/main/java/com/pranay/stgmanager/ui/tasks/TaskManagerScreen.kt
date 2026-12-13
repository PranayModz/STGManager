package com.pranay.stgmanager.ui.tasks

import com.pranay.stgmanager.scheduler.SmartScheduler
import com.pranay.stgmanager.data.repository.SchedulePreferences
import com.pranay.stgmanager.ui.components.CalendarField

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.viewmodel.TaskViewModel
import java.time.LocalDate
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalTime
import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter

@Composable
fun TaskManagerScreen(
    vm: TaskViewModel = com.pranay.stgmanager.ui.auth.workspaceTaskViewModel()
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val timeContext = com.pranay.stgmanager.ui.auth.workspaceContext()
    val timeRepo = remember(timeContext) { com.pranay.stgmanager.data.repository.TaskTimeRepository(timeContext) }
    val timeChanges by timeRepo.changes.collectAsStateWithLifecycle(initialValue = emptyList())
    var rescheduleId by remember { mutableStateOf<Long?>(null) }
    val completions by vm.completions.collectAsStateWithLifecycle()

    val focusSession by vm.focusSession.collectAsStateWithLifecycle()

    val focusMessage by vm.focusMessage.collectAsStateWithLifecycle()

    var selectedType by rememberSaveable {
        mutableStateOf("Daily")
    }

    var showEditor by rememberSaveable {
        mutableStateOf(false)
    }

    var editingTask by remember {
        mutableStateOf<TaskEntity?>(null)
    }

    var deletingTask by remember {
        mutableStateOf<TaskEntity?>(null)
    }

    val today = LocalDate.now()

    val completedIds = completions
        .filter { it.date == today.toString() }
        .map { it.taskId }
        .toSet()

    val visibleTasks = tasks.filter {
        it.type == selectedType
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                "My Tasks",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "Plan your work. Build your future.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 14.sp
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Daily", "Weekly", "One-time").forEach { type ->

                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type) }
                    )
                }
            }

            if (focusMessage.isNotBlank()) {

                Text(
                    focusMessage,
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 12.sp
                )
            }

            if (visibleTasks.isEmpty()) {

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )

                        Text("No $selectedType tasks yet")

                        Button(
                            onClick = {
                                editingTask = null
                                showEditor = true
                            }
                        ) {
                            Text("Create First Task")
                        }
                    }
                }

            } else {

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 90.dp)
                ) {
                    items(
                        visibleTasks,
                        key = { it.id }
                    ) { task ->

                        val completed = task.id in completedIds
                        val scheduledToday = task.isScheduledOn(today)
                        val displayedTime = if (scheduledToday)
                            com.pranay.stgmanager.scheduler.TaskTimes.time(task, today, timeChanges)
                        else task.startTime

                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {

                                Row(
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = completed,
                                        enabled = scheduledToday && focusSession?.taskId != task.id,
                                        onCheckedChange = {
                                            vm.setCompleted(task, it, today)
                                        }
                                    )

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            task.title,
                                            fontSize = 18.sp,
                                            fontWeight = FontWeight.Bold
                                        )

                                        Text(
                                            "${task.category} | ${task.type}",
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 12.sp
                                        )
                                    }

                                    IconButton(
                                        onClick = {
                                            editingTask = task
                                            showEditor = true
                                        }
                                    ) {
                                        Icon(Icons.Default.Edit, "Edit")
                                    }

                                    IconButton(
                                        onClick = {
                                            deletingTask = task
                                        }
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            "Delete",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }

                                HorizontalDivider()

                                Text(
                                    "${TimeUtils.formatTime(displayedTime)} | ${TimeUtils.formatDuration(task.durationMinutes)}"
                                )

                                Text(
                                    "Priority: ${task.priority}",
                                    color = when(task.priority) {
                                        "High" -> MaterialTheme.colorScheme.error
                                        "Medium" -> com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E))
                                        else -> com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF6EE7B7), Color(0xFF047857))
                                    }
                                )

                                Text(
                                    when {
                                        focusSession?.taskId == task.id ->
                                            if (focusSession?.runningSince != null)
                                                "In Progress"
                                            else "Paused"
                                        completed -> "Completed today"
                                        scheduledToday -> "Pending today"
                                        else -> "Not scheduled today"
                                    },
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )

                                // STG_DIRECT_ALARM_V1

                                HorizontalDivider()

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {

                                    Icon(
                                        imageVector = if (task.reminderEnabled)
                                            Icons.Default.NotificationsActive
                                        else
                                            Icons.Default.NotificationsOff,

                                        contentDescription = null,

                                        tint = if (task.reminderEnabled)
                                            MaterialTheme.colorScheme.primary
                                        else
                                            MaterialTheme.colorScheme.onSurfaceVariant,

                                        modifier = Modifier.size(25.dp)
                                    )

                                    Spacer(Modifier.width(10.dp))

                                    Column(
                                        modifier = Modifier.weight(1f)
                                    ) {

                                        Text(
                                            "Task Alarm",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        )

                                        Text(
                                            if (task.reminderEnabled)
                                                "Alarm enabled"
                                            else
                                                "Alarm disabled",

                                            fontSize = 11.sp,

                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Switch(
                                        checked = task.reminderEnabled,
                                        onCheckedChange = { enabled ->

                                            vm.saveTask(
                                                task.copy(
                                                    reminderEnabled = enabled
                                                )
                                            )
                                        }
                                    )
                                }

                                // STG_FOCUS_CONTROLS_V1

                                HorizontalDivider()

                                com.pranay.stgmanager.ui.focus.FocusTaskControls(
                                    task = task,
                                    session = focusSession,
                                    completed = completed,
                                    scheduledToday = scheduledToday,
                                    vm = vm
                                )

                                if (focusSession?.taskId != task.id) {
                                    OutlinedButton(
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = { rescheduleId = task.id }
                                    ) {
                                        Icon(Icons.Default.Schedule, null)
                                        Spacer(Modifier.width(8.dp))
                                        Text("Reschedule")
                                    }
                                }
                                if (task.notes.isNotBlank()) {
                                    Text(
                                        task.notes,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            modifier = Modifier.align(Alignment.BottomEnd),
            onClick = {
                editingTask = null
                showEditor = true
            },
            containerColor = Color(0xFF7C3AED),
            contentColor = Color.White
        ) {
            Icon(Icons.Default.Add, "Add Task")
        }
    }

    if (showEditor) {
        TaskEditorDialog(
            task = editingTask,
            initialType = selectedType,
            onDismiss = { showEditor = false },
            onSave = {
                vm.saveTask(it)
                selectedType = it.type
                showEditor = false
            }
        )
    }

    rescheduleId?.let { id ->
        TaskRescheduleDialog(id, onDismiss = { rescheduleId = null }, onSaved = { rescheduleId = null })
    }
    deletingTask?.let { task ->
        AlertDialog(
            onDismissRequest = { deletingTask = null },
            title = { Text("Delete Task?") },
            text = {
                Text(
                    "Remove ${task.title}? Previous completion history will remain saved."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteTask(task)
                        deletingTask = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { deletingTask = null }
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun TaskEditorDialog(
    task: TaskEntity?,
    initialType: String,
    onDismiss: () -> Unit,
    onSave: (TaskEntity) -> Unit
) {
    var reminderEnabled by remember {
        mutableStateOf(task?.reminderEnabled ?: false)
    }

    var title by remember {
        mutableStateOf(task?.title ?: "")
    }

    var category by remember {
        mutableStateOf(task?.category ?: "Personal")
    }

    var type by remember {
        mutableStateOf(task?.type ?: initialType)
    }

    var priority by remember {
        mutableStateOf(task?.priority ?: "Medium")
    }

    var startTime by remember {
        mutableStateOf(task?.startTime ?: "09:00")
    }

    var duration by remember {
        mutableStateOf(
            task?.durationMinutes?.toString() ?: "30"
        )
    }

    var date by remember {
        mutableStateOf(
            task?.scheduledDate ?: LocalDate.now().toString()
        )
    }

    var notes by remember {
        mutableStateOf(task?.notes ?: "")
    }

    var weekdays by remember {
        mutableStateOf(
            task?.weekdays?.split(",")
                ?.mapNotNull { it.toIntOrNull() }
                ?.toSet()
                ?: setOf(1, 2, 3, 4, 5)
        )
    }

    val parsedTime = runCatching {
        LocalTime.parse(startTime)
    }.getOrNull()

    val parsedDate = runCatching {
        LocalDate.parse(date)
    }.getOrNull()

    val parsedDuration = duration.toIntOrNull()

    // STG_SMART_SCHEDULING_V1

    val scheduleContext = com.pranay.stgmanager.ui.auth.workspaceContext()

    val scheduleVm: TaskViewModel = com.pranay.stgmanager.ui.auth.workspaceTaskViewModel()

    val existingTasks by scheduleVm.tasks
        .collectAsStateWithLifecycle()

    val schedulePreferences = remember(scheduleContext) {
        SchedulePreferences(scheduleContext)
    }

    val sleepSettings by schedulePreferences.settings
        .collectAsState(initial = null)

    val checkDates = remember(parsedDate, type, weekdays) {

        parsedDate?.let {
            SmartScheduler.occurrenceDates(
                it, type, weekdays
            )
        }.orEmpty()
    }

    val conflicts = remember(
        checkDates,
        parsedTime,
        parsedDuration,
        existingTasks,
        sleepSettings,
        task?.id
    ) {

        val sleep = sleepSettings

        if (sleep != null &&
            parsedTime != null &&
            parsedDuration != null &&
            parsedDuration in 1..1440
        ) {

            SmartScheduler.seriesConflicts(
                dates = checkDates,
                startTime = parsedTime.toString(),
                duration = parsedDuration,
                tasks = existingTasks,
                sleep = sleep,
                excludeId = task?.id ?: 0L
            )

        } else emptyList()
    }

    var allowConflict by remember(
        date, startTime, duration,
        type, weekdays, conflicts
    ) {
        mutableStateOf(false)
    }

    var suggestedTimes by remember(
        date, startTime, duration,
        type, weekdays, existingTasks, sleepSettings
    ) {
        mutableStateOf<List<String>>(emptyList())
    }

    var suggestionsChecked by remember(
        date, startTime, duration,
        type, weekdays, existingTasks, sleepSettings
    ) {
        mutableStateOf(false)
    }

    val valid = title.isNotBlank() &&
        parsedTime != null &&
        parsedDate != null &&
        parsedDuration != null &&
        parsedDuration in 1..1440 &&
        (type != "Weekly" || weekdays.isNotEmpty())

    AlertDialog(
        onDismissRequest = onDismiss,

        title = {
            Text(
                if (task == null) "Create Task"
                else "Edit Task"
            )
        },

        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task name") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )

                SelectionField(
                    label = "Category",
                    options = listOf(
                        "Study", "Work", "Gym",
                        "Coding", "Health", "Personal", "Other"
                    ),
                    selected = category,
                    onSelect = { category = it }
                )

                SelectionField(
                    label = "Task type",
                    options = listOf(
                        "Daily", "Weekly", "One-time"
                    ),
                    selected = type,
                    onSelect = { type = it }
                )

                if (type == "Weekly") {

                    Text("Repeat on")

                    listOf(
                        listOf(1, 2, 3, 4),
                        listOf(5, 6, 7)
                    ).forEach { group ->

                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(5.dp)
                        ) {

                            group.forEach { day ->

                                FilterChip(
                                    selected = day in weekdays,
                                    onClick = {
                                        weekdays =
                                            if (day in weekdays)
                                                weekdays - day
                                            else weekdays + day
                                    },
                                    label = {
                                        Text(
                                            listOf(
                                                "Mon", "Tue", "Wed",
                                                "Thu", "Fri", "Sat", "Sun"
                                            )[day - 1]
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                SelectionField(
                    label = "Priority",
                    options = listOf("Low", "Medium", "High"),
                    selected = priority,
                    onSelect = { priority = it }
                )

                CalendarField(
                    label = "Start Date",
                    date = date,
                    onSelected = { date = it }
                )

                StartTimePicker(
                    selectedTime = startTime,
                    onTimeSelected = {
                        startTime = it
                    }
                )

                DurationSelector(
                    durationMinutes = duration.toIntOrNull() ?: 0,
                    onDurationChanged = {
                        duration = it.toString()
                    }
                )

                if (
                    parsedTime != null &&
                    parsedDuration != null &&
                    parsedDuration in 1..1440
                ) {
                    val endTime = parsedTime
                        .plusMinutes(parsedDuration.toLong())
                        .format(DateTimeFormatter.ofPattern("HH:mm"))

                    val overnight = parsedTime.toSecondOfDay() +
                        parsedDuration * 60 >= 86400

                    Text(
                        "End time: ${TimeUtils.formatTime(endTime)}" +
                            if (overnight) " (next day)" else "",
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (sleepSettings == null) {

                    Text("Loading schedule preferences...")

                } else if (
                    parsedDate != null &&
                    parsedTime != null &&
                    parsedDuration != null &&
                    parsedDuration in 1..1440 &&
                    checkDates.isNotEmpty()
                ) {

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (conflicts.isEmpty())
                                com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF19332F), Color(0xFFD1FAE5))
                            else com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF352B35), Color(0xFFFFEDD5))
                        )
                    ) {

                        Column(
                            Modifier.padding(14.dp),
                            verticalArrangement =
                                Arrangement.spacedBy(10.dp)
                        ) {

                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {

                                Icon(
                                    if (conflicts.isEmpty())
                                        Icons.Default.CheckCircle
                                    else Icons.Default.Warning,
                                    contentDescription = null,
                                    tint = if (conflicts.isEmpty())
                                        com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF34D399), Color(0xFF047857))
                                    else com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E))
                                )

                                Spacer(Modifier.width(8.dp))

                                Text(
                                    if (conflicts.isEmpty())
                                        "Schedule Available"
                                    else "Time Conflict Detected",
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            conflicts.forEach { warning ->

                                Text(
                                    warning,
                                    color = com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E)),
                                    fontSize = 12.sp
                                )
                            }

                            Text(
                                if (type == "One-time")
                                    "Checking selected date"
                                else
                                    "Checking first 7 days of recurrence",
                                fontSize = 11.sp
                            )

                            OutlinedButton(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {

                                    suggestedTimes =
                                        SmartScheduler.suggestTimes(
                                            dates = checkDates,
                                            duration = parsedDuration,
                                            tasks = existingTasks,
                                            sleep = sleepSettings!!,
                                            excludeId = task?.id ?: 0L,
                                            preferredTime =
                                                parsedTime.toString()
                                        )

                                    suggestionsChecked = true
                                }
                            ) {
                                Text("Find Available Times")
                            }

                            if (suggestionsChecked &&
                                suggestedTimes.isEmpty()
                            ) {

                                Text(
                                    "No suitable time found. " +
                                    "Try a shorter duration.",
                                    color = com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E)),
                                    fontSize = 12.sp
                                )
                            }

                            suggestedTimes.forEach { time ->

                                OutlinedButton(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        startTime = time
                                        allowConflict = false
                                    }
                                ) {

                                    Text(
                                        TimeUtils.formatTime(time) +
                                        " - " +
                                        TimeUtils.formatEndTime(
                                            time, parsedDuration
                                        ),
                                        fontSize = 12.sp
                                    )
                                }
                            }

                            if (conflicts.isNotEmpty()) {

                                Row(
                                    verticalAlignment =
                                        Alignment.CenterVertically
                                ) {

                                    Checkbox(
                                        checked = allowConflict,
                                        onCheckedChange = {
                                            allowConflict = it
                                        }
                                    )

                                    Text(
                                        "Keep conflicting time anyway",
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }


                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2
                )

                Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant
    )
) {
    Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "Task Reminder",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )

                Text(
                    if (reminderEnabled)
                        "Reminder enabled"
                    else
                        "Reminder disabled",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontSize = 12.sp
                )
            }

            Switch(
                checked = reminderEnabled,
                onCheckedChange = {
                    reminderEnabled = it
                }
            )
        }

        if (reminderEnabled) {
            HorizontalDivider()

            Text(
                "Alarm scheduled for",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontSize = 12.sp
            )

            Text(
                TimeUtils.formatTime(startTime),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                "You will receive a reminder at the scheduled time.",
                fontSize = 12.sp
            )
        }
    }
}
            }
        },

        confirmButton = {

            Button(
                enabled = valid && sleepSettings != null && (conflicts.isEmpty() || allowConflict),
                onClick = {
                    onSave(
                        TaskEntity(
                            id = task?.id ?: 0,
                            title = title.trim(),
                            category = category,
                            type = type,
                            priority = priority,
                            startTime = parsedTime!!.format(
                                DateTimeFormatter.ofPattern("HH:mm")
                            ),
                            durationMinutes = parsedDuration!!,
                            scheduledDate = parsedDate!!.toString(),
                            weekdays = weekdays.sorted().joinToString(","),
                            reminderEnabled = reminderEnabled,
                            notes = notes.trim(),
                            createdAt = task?.createdAt
                                ?: System.currentTimeMillis()
                        )
                    )
                }
            ) {
                Text("Save Task")
            }
        },

        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SelectionField(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    var expanded by remember {
        mutableStateOf(false)
    }

    Column {

        Text(label, fontSize = 12.sp)

        Box {

            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {

                Text(
                    selected,
                    modifier = Modifier.weight(1f)
                )

                Icon(
                    Icons.Default.ArrowDropDown,
                    contentDescription = null
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {

                options.forEach { option ->

                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            onSelect(option)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}


@Composable
private fun StartTimePicker(
    selectedTime: String,
    onTimeSelected: (String) -> Unit
) {

    val context = LocalContext.current

    val time = runCatching {
        LocalTime.parse(selectedTime)
    }.getOrDefault(LocalTime.of(9, 0))

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        Text(
            "Starting Time",
            fontSize = 12.sp
        )

        OutlinedButton(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),

            shape = RoundedCornerShape(12.dp),

            onClick = {

                TimePickerDialog(
                    context,
                    { _, hour, minute ->

                        onTimeSelected(
                            LocalTime.of(hour, minute)
                                .format(
                                    DateTimeFormatter.ofPattern("HH:mm")
                                )
                        )
                    },
                    time.hour,
                    time.minute,
                    false
                ).show()
            }
        ) {

            Icon(
                Icons.Default.Schedule,
                contentDescription = null
            )

            Spacer(Modifier.width(12.dp))

            Text(
                TimeUtils.formatTime(selectedTime),
                modifier = Modifier.weight(1f),
                fontSize = 16.sp
            )

            Icon(
                Icons.Default.ArrowDropDown,
                contentDescription = "Select time"
            )
        }
    }
}

@Composable
private fun DurationSelector(
    durationMinutes: Int,
    onDurationChanged: (Int) -> Unit
) {

    val hours = durationMinutes / 60
    val minutes = durationMinutes % 60

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {

        Text(
            "Task Duration",
            fontWeight = FontWeight.Medium,
            fontSize = 14.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            DurationCounter(
                modifier = Modifier.weight(1f),
                value = hours,
                label = "Hours",

                onIncrease = {
                    if (durationMinutes + 60 <= 1440) {
                        onDurationChanged(
                            durationMinutes + 60
                        )
                    }
                },

                onDecrease = {
                    if (hours > 0) {
                        onDurationChanged(
                            durationMinutes - 60
                        )
                    }
                }
            )

            DurationCounter(
                modifier = Modifier.weight(1f),
                value = minutes,
                label = "Minutes",

                onIncrease = {
                    if (durationMinutes < 1440) {
                        onDurationChanged(
                            durationMinutes + 1
                        )
                    }
                },

                onDecrease = {
                    if (durationMinutes > 0) {
                        onDurationChanged(
                            durationMinutes - 1
                        )
                    }
                }
            )
        }

        Text(
            "Total: ${TimeUtils.formatDuration(durationMinutes)}",
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.Bold
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {

            listOf(15, 30, 60, 90).forEach { preset ->

                FilterChip(
                    selected = durationMinutes == preset,
                    onClick = {
                        onDurationChanged(preset)
                    },
                    label = {
                        Text(
                            TimeUtils.formatDuration(preset),
                            fontSize = 10.sp
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun DurationCounter(
    modifier: Modifier = Modifier,
    value: Int,
    label: String,
    onIncrease: () -> Unit,
    onDecrease: () -> Unit
) {

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),

            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            IconButton(onClick = onIncrease) {

                Icon(
                    Icons.Default.KeyboardArrowUp,
                    contentDescription = "Increase $label",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                value.toString().padStart(2, '0'),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold
            )

            IconButton(onClick = onDecrease) {

                Icon(
                    Icons.Default.KeyboardArrowDown,
                    contentDescription = "Decrease $label",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Text(
                label,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
