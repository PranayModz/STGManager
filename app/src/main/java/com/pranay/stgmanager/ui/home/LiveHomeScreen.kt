package com.pranay.stgmanager.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pranay.stgmanager.viewmodel.TaskViewModel
import java.time.LocalDate
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

private val Purple: Color
    @Composable get() = MaterialTheme.colorScheme.primary
private val Blue: Color
    @Composable get() = MaterialTheme.colorScheme.secondary
private val Muted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val Panel: Color
    @Composable get() = MaterialTheme.colorScheme.surface
private val Green: Color
    @Composable get() = com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFF34D399), Color(0xFF047857))

@Composable
fun LiveHomeScreen(
    onCreateTask: () -> Unit,
    vm: TaskViewModel = com.pranay.stgmanager.ui.auth.workspaceTaskViewModel()
) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val completions by vm.completions.collectAsStateWithLifecycle()
    val timeChanges by vm.timeChanges.collectAsStateWithLifecycle()
    val focusSession by vm.focusSession.collectAsStateWithLifecycle()

    var today by remember {
        mutableStateOf(LocalDate.now())
    }

    var currentTime by remember {
        mutableStateOf(LocalTime.now())
    }

    LaunchedEffect(Unit) {
        while (true) {
            today = LocalDate.now()
            currentTime = LocalTime.now()
            delay(30000L)
        }
    }

    val todayTasks = tasks.filter {
        it.isScheduledOn(today)
    }.sortedBy { com.pranay.stgmanager.scheduler.TaskTimes.time(it, today, timeChanges) }

    val todayTaskIds = todayTasks.map { it.id }.toSet()

    val todayCompletions = completions.filter {
        it.date == today.toString() &&
        it.taskId in todayTaskIds
    }

    val completedIds = todayCompletions
        .map { it.taskId }
        .toSet()

    val plannedIds = todayTasks.map { it.id }.toSet()

    val total = todayTasks.size
    val completed = completedIds.size

    val pendingTasks = todayTasks.filter {
        it.id !in completedIds
    }

    val progress = if (total == 0) {
        0f
    } else {
        completed.toFloat() / total
    }

    val percentage = (progress * 100).toInt()

    val actualRecords = todayCompletions.filter { it.actualFocusSeconds != null }
    val productiveMinutes = todayCompletions.sumOf {
        it.durationMinutes
    }

    val activeDates = completions.map {
        it.date
    }.toSet()

    val streak = remember(activeDates, today) {
        var date = today
        var count = 0

        if (date.toString() !in activeDates) {
            date = date.minusDays(1)
        }

        while (date.toString() in activeDates) {
            count++
            date = date.minusDays(1)
        }

        count
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(900),
        label = "Daily Progress"
    )

    val greeting = when (currentTime.hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..20 -> "Good evening"
        else -> "Hello"
    }

    val timeLabel = if (actualRecords.isEmpty()) "--"
        else TimeUtils.formatWorkSeconds(actualRecords.sumOf { it.actualFocusSeconds ?: 0L })

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        Text(
            "STG MANAGER",
            color = Purple,
            fontWeight = FontWeight.Bold,
            fontSize = 12.sp,
            letterSpacing = 2.sp
        )

        Text(
            "$greeting!",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            today.format(
                DateTimeFormatter.ofPattern(
                    "EEEE, dd MMMM yyyy",
                    Locale.ENGLISH
                )
            ),
            color = Muted,
            fontSize = 13.sp
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primaryContainer,
                            MaterialTheme.colorScheme.secondaryContainer
                        )
                    ),
                    RoundedCornerShape(24.dp)
                )
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                Text("Today's Progress", color = Muted)

                Text(
                    "$percentage%",
                    color = Purple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 38.sp
                )

                Text("$completed of $total tasks completed")

                Text(
                    when {
                        total == 0 -> "Plan your first task."
                        completed == total -> "All tasks completed!"
                        else -> "${pendingTasks.size} more tasks to go."
                    },
                    color = Muted,
                    fontSize = 12.sp
                )
            }

            Box(
                modifier = Modifier.size(90.dp),
                contentAlignment = Alignment.Center
            ) {

                CircularProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxSize(),
                    color = Purple,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 8.dp
                )

                Text(
                    "$percentage%",
                    color = Purple,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            DashboardStat(
                Modifier.weight(1f),
                Icons.Default.LocalFireDepartment,
                TimeUtils.formatStreak(streak),
                "Streak",
                Color(0xFFFB923C)
            )

            DashboardStat(
                Modifier.weight(1f),
                Icons.Default.Timer,
                timeLabel,
                "Actual work",
                Blue
            )

            DashboardStat(
                Modifier.weight(1f),
                Icons.Default.CheckCircle,
                "${pendingTasks.size}",
                "Pending",
                Purple
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                "Today's Tasks",
                modifier = Modifier.weight(1f),
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold
            )

            TextButton(onClick = onCreateTask) {
                Text("View All")
            }
        }

        if (todayTasks.isEmpty()) {

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                )
            ) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Icon(
                        Icons.Default.DateRange,
                        contentDescription = null,
                        tint = Purple,
                        modifier = Modifier.size(44.dp)
                    )

                    Text("No tasks scheduled today")

                    Button(onClick = onCreateTask) {
                        Text("Manage Tasks")
                    }
                }
            }
        }

        todayTasks.forEach { task ->

            val done = task.id in completedIds
            val effectiveTime = com.pranay.stgmanager.scheduler.TaskTimes.time(task, today, timeChanges)

            val overdue = !done &&
                LocalTime.parse(effectiveTime)
                    .isBefore(currentTime)

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                )
            ) {

                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {

                    Checkbox(
                        checked = done,
                        enabled = focusSession?.taskId != task.id,
                        onCheckedChange = {
                            vm.setCompleted(task, it, today)
                        }
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {

                        Text(
                            task.title,
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "${task.category} | ${TimeUtils.formatDuration(task.durationMinutes)}",
                            fontSize = 12.sp,
                            color = Muted
                        )

                        Text(
                            when {
                                done -> "Completed"
                                focusSession?.taskId == task.id -> if (focusSession?.runningSince == null) "Paused" else "In Progress"
                                overdue -> "Start time passed"
                                else -> "Upcoming"
                            },
                            color = when {
                                done -> Green
                                overdue -> com.pranay.stgmanager.ui.theme.AdaptiveColor(Color(0xFFFBBF24), Color(0xFF92400E))
                                else -> Purple
                            },
                            fontSize = 11.sp
                        )
                    }

                    Text(
                        TimeUtils.formatTime(effectiveTime),
                        color = Purple,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Text(
            "Weekly Activity",
            fontWeight = FontWeight.Bold,
            fontSize = 21.sp
        )

        val dates = (6 downTo 0).map {
            today.minusDays(it.toLong())
        }

        val counts = dates.map { date ->
            completions.count {
                it.date == date.toString()
            }
        }

        WeeklyActivityCard(
            dates = dates,
            counts = counts
        )

        Text(
            "Category Progress",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        val categories = todayCompletions
            .groupBy { it.category }

        if (categories.isEmpty()) {
            Text(
                "Complete tasks to unlock your progress.",
                color = Muted,
                fontSize = 13.sp
            )
        }

        categories.forEach { (category, records) ->

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = Panel
                ),
                shape = RoundedCornerShape(16.dp)
            ) {

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {

                    Row {

                        Text(
                            category,
                            modifier = Modifier.weight(1f),
                            fontWeight = FontWeight.Bold
                        )

                        Text(
                            "${records.size} completed",
                            color = Green,
                            fontSize = 12.sp
                        )
                    }

                    LinearProgressIndicator(
                        progress = {
                            records.size.toFloat() /
                                completed.coerceAtLeast(1)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        color = Purple,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Text(
                        "Share of today's completed tasks",
                        fontSize = 11.sp,
                        color = Muted
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun DashboardStat(
    modifier: Modifier,
    icon: ImageVector,
    value: String,
    label: String,
    color: Color
) {

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = Panel
        )
    ) {

        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {

            Icon(
                icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(25.dp)
            )

            Text(
                value,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )

            Text(
                label,
                color = Muted,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun WeeklyActivityCard(
    dates: List<LocalDate>,
    counts: List<Int>
) {

    val maxCount = counts.maxOrNull()
        ?.coerceAtLeast(1) ?: 1

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Panel
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Text(
                "${counts.sum()} tasks completed in the last 7 days",
                fontSize = 13.sp,
                color = Muted
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {

                dates.forEachIndexed { index, date ->

                    val count = counts[index]

                    val ratio by animateFloatAsState(
                        targetValue =
                            count.toFloat() / maxCount,
                        animationSpec = tween(800),
                        label = "Weekly Activity"
                    )

                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {

                        Text(
                            "$count",
                            color = Purple,
                            fontSize = 11.sp
                        )

                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(100.dp)
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(7.dp)
                                ),
                            contentAlignment = Alignment.BottomCenter
                        ) {

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(100.dp * ratio)
                                    .background(
                                        if (index == 6) Purple
                                        else MaterialTheme.colorScheme.secondary,
                                        RoundedCornerShape(7.dp)
                                    )
                            )
                        }

                        Text(
                            date.format(
                                DateTimeFormatter.ofPattern(
                                    "EEE",
                                    Locale.ENGLISH
                                )
                            ),
                            fontSize = 10.sp,
                            color = Muted
                        )
                    }
                }
            }
        }
    }
}
