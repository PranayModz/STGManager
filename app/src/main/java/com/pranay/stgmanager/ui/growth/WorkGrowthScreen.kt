package com.pranay.stgmanager.ui.growth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pranay.stgmanager.viewmodel.TaskViewModel
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalDate
import kotlinx.coroutines.delay

@Composable
fun WorkGrowthScreen(vm: TaskViewModel = com.pranay.stgmanager.ui.auth.workspaceTaskViewModel()) {
    val tasks by vm.tasks.collectAsStateWithLifecycle()
    val completions by vm.completions.collectAsStateWithLifecycle()
    var period by rememberSaveable { mutableStateOf("Weekly") }
    var offset by rememberSaveable { mutableIntStateOf(0) }
    var today by remember { mutableStateOf(LocalDate.now()) }
    LaunchedEffect(Unit) { while (true) { today = LocalDate.now(); delay(30000L) } }
    val ref = when (period) {
        "Daily" -> today.minusDays(offset.toLong())
        "Monthly" -> today.minusMonths(offset.toLong())
        else -> today.minusWeeks(offset.toLong())
    }
    val start = when (period) {
        "Daily" -> ref
        "Monthly" -> ref.withDayOfMonth(1)
        else -> ref.minusDays(ref.dayOfWeek.value.toLong()-1)
    }
    val end = minOf(today, when(period) {
        "Daily" -> start
        "Monthly" -> start.plusMonths(1).minusDays(1)
        else -> start.plusDays(6)
    })
    val days = generateSequence(start) { it.plusDays(1) }.takeWhile { !it.isAfter(end) }.toList()
    val records = completions.filter { it.date >= start.toString() && it.date <= end.toString() }
    val measured = records.filter { it.actualFocusSeconds != null }
    val planned = days.sumOf { day ->
        val done = records.filter { it.date == day.toString() }.associateBy { it.taskId }
        val scheduled = tasks.filter { it.isScheduledOn(day) }.associateBy { it.id }
        (done.keys + scheduled.keys).sumOf { id -> done[id]?.durationMinutes ?: scheduled[id]?.durationMinutes ?: 0 }
    }
    val plannedCount = days.sumOf { day ->
        (tasks.filter { it.isScheduledOn(day) }.map { it.id } + records.filter { it.date == day.toString() }.map { it.taskId }).distinct().size
    }
    val rate = if (plannedCount == 0) 0f else records.size.toFloat()/plannedCount
    val dates = completions.mapNotNull { runCatching { LocalDate.parse(it.date) }.getOrNull() }.filter { !it.isAfter(today) }.distinct().sorted()
    val dateSet = dates.toSet()
    var cursor = if (today in dateSet) today else today.minusDays(1)
    var streak = 0
    while (cursor in dateSet) { streak++; cursor = cursor.minusDays(1) }
    var best = 0; var run = 0; var previous: LocalDate? = null
    for (day in dates) { run = if (previous?.plusDays(1) == day) run+1 else 1; best = maxOf(best,run); previous = day }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Your Growth", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        // STG_ACHIEVEMENTS_V1
        AchievementCard(completions, today)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Daily", "Weekly", "Monthly").forEach { item -> FilterChip(selected = period == item, onClick = { period = item; offset = 0 }, label = { Text(item) }) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { offset++ }) { Text("Previous") }
            Text("$start - $end", Modifier.weight(1f), fontSize = 11.sp)
            TextButton(enabled = offset > 0, onClick = { offset-- }) { Text("Next") }
        }
        Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Completion", fontWeight = FontWeight.Bold)
            Text("${(rate*100).toInt()}% | ${records.size} of $plannedCount tasks")
            LinearProgressIndicator(progress = { rate.coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth())
            Text("Planned Time: ${TimeUtils.formatDuration(planned)}")
            Text("Actual Work Time: " + if (measured.isEmpty()) "Not recorded" else TimeUtils.formatWorkSeconds(measured.sumOf { it.actualFocusSeconds ?: 0L }))
            Text("${measured.size} of ${records.size} completed tasks timed", fontSize = 12.sp)
            Text("Current streak: $streak days | Best: $best days")
        } }
        Text("Category Performance", fontWeight = FontWeight.Bold, fontSize = 19.sp)
        val categories = (tasks.map { it.category } + records.map { it.category }).distinct()
        categories.forEach { category ->
            val group = records.filter { it.category == category }
            val timed = group.filter { it.actualFocusSeconds != null }
            val count = days.sumOf { day ->
                val done = records.filter { it.date == day.toString() }.associateBy { it.taskId }
                val scheduled = tasks.filter { it.isScheduledOn(day) }.associateBy { it.id }
                (done.keys + scheduled.keys).count { id -> (done[id]?.category ?: scheduled[id]?.category) == category }
            }
            if (count > 0) {
                Text("$category: ${group.size}/$count completed")
                LinearProgressIndicator(progress = { (group.size.toFloat()/count).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth())
                Text(if (timed.isEmpty()) "Work time not recorded" else TimeUtils.formatWorkSeconds(timed.sumOf { it.actualFocusSeconds ?: 0L }), fontSize = 12.sp)
            }
        }
        Text("Daily Activity & History", fontWeight = FontWeight.Bold, fontSize = 19.sp)
        days.asReversed().forEach { day ->
            val done = records.filter { it.date == day.toString() }
            val count = (tasks.filter { it.isScheduledOn(day) }.map { it.id } + done.map { it.taskId }).distinct().size
            val timed = done.filter { it.actualFocusSeconds != null }
            Text("$day | ${done.size}/$count completed")
            LinearProgressIndicator(progress = { if (count == 0) 0f else (done.size.toFloat()/count).coerceIn(0f,1f) }, modifier = Modifier.fillMaxWidth())
            Text(if (timed.isEmpty()) "Work time not recorded" else TimeUtils.formatWorkSeconds(timed.sumOf { it.actualFocusSeconds ?: 0L }), fontSize = 12.sp)
        }
        Text("Actual time is from finished focus sessions only. Planned totals use the current schedule and saved completions.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
