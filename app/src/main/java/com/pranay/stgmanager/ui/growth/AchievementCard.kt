package com.pranay.stgmanager.ui.growth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranay.stgmanager.data.model.TaskCompletion
import java.time.LocalDate

private data class Milestone(val title: String, val description: String, val current: Long, val goal: Long, val unit: String) {
    val unlocked get() = current >= goal
}

@Composable
internal fun AchievementCard(completions: List<TaskCompletion>, today: LocalDate) {
    val milestones = remember(completions, today) {
        val history = completions.filter {
            runCatching { !LocalDate.parse(it.date).isAfter(today) }.getOrDefault(false)
        }.distinctBy { it.taskId to it.date }
        val dates = history.map { LocalDate.parse(it.date) }.distinct().sorted()
        var best = 0L
        var run = 0L
        var previous: LocalDate? = null
        for (day in dates) {
            run = if (previous?.plusDays(1) == day) run + 1 else 1
            best = maxOf(best, run)
            previous = day
        }
        val count = history.size.toLong()
        val minutes = history.sumOf { (it.actualFocusSeconds ?: 0L).coerceAtLeast(0L) } / 60L
        listOf(
            Milestone("First Step", "Complete your first task", count, 1, "tasks"),
            Milestone("Task Builder", "Complete 10 tasks", count, 10, "tasks"),
            Milestone("Task Master", "Complete 100 tasks", count, 100, "tasks"),
            Milestone("Weekly Warrior", "Complete a task on 7 consecutive days", best, 7, "days"),
            Milestone("Consistency Champion", "Complete a task on 30 consecutive days", best, 30, "days"),
            Milestone("Deep Focus", "Record 1 hour of actual focus", minutes, 60, "min"),
            Milestone("Focus Pro", "Record 10 hours of actual focus", minutes, 600, "min"),
            Milestone("Focus Legend", "Record 50 hours of actual focus", minutes, 3000, "min")
        )
    }
    val unlocked = milestones.count { it.unlocked }
    var expanded by rememberSaveable { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Achievements & Badges", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("$unlocked of ${milestones.size} unlocked", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("\uD83C\uDFC6", fontSize = 30.sp)
            }
            val overall by animateFloatAsState(unlocked.toFloat() / milestones.size, label = "achievement progress")
            LinearProgressIndicator(progress = { overall }, modifier = Modifier.fillMaxWidth())
            OutlinedButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
                Text(if (expanded) "Hide Badges" else "View All Badges")
            }
            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    milestones.forEach { badge ->
                        Card(colors = CardDefaults.cardColors(containerColor = if (badge.unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                            Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(if (badge.unlocked) "\uD83C\uDFC5" else "\uD83D\uDD12", fontSize = 24.sp)
                                    Column(Modifier.weight(1f)) {
                                        Text(badge.title, fontWeight = FontWeight.Bold)
                                        Text(badge.description, fontSize = 12.sp)
                                    }
                                }
                                val progress by animateFloatAsState((badge.current.toDouble() / badge.goal).coerceIn(0.0, 1.0).toFloat(), label = badge.title)
                                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                                Text(if (badge.unlocked) "Unlocked" else "${badge.current} / ${badge.goal} ${badge.unit}", fontSize = 12.sp)
                            }
                        }
                    }
                    Text("Badges use saved completion and focus history. Undoing a completion can change your badges.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}