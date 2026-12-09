package com.pranay.stgmanager.ui.focus

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pranay.stgmanager.data.model.FocusSession
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.viewmodel.TaskViewModel
import kotlinx.coroutines.delay
import java.util.Locale

private fun formatTimer(seconds: Long): String {

    val safe = seconds.coerceAtLeast(0)

    return String.format(
        Locale.ENGLISH,
        "%02d:%02d:%02d",
        safe / 3600,
        (safe % 3600) / 60,
        safe % 60
    )
}

@Composable
fun FocusTaskControls(
    task: TaskEntity,
    session: FocusSession?,
    completed: Boolean,
    scheduledToday: Boolean,
    vm: TaskViewModel
) {

    val active = session?.takeIf {
        it.taskId == task.id
    }

    if (active == null) {

        if (!completed && scheduledToday) {

            Button(
                modifier = Modifier.fillMaxWidth(),

                enabled = session == null,

                onClick = {
                    vm.startFocus(task.id)
                }
            ) {

                Icon(Icons.Default.PlayArrow, null)

                Spacer(Modifier.width(8.dp))

                Text(
                    if (session == null)
                        "Start Task"
                    else
                        "Another session is active"
                )
            }
        }

        return
    }

    var now by remember {
        mutableStateOf(System.currentTimeMillis())
    }

    LaunchedEffect(active.runningSince) {

        now = System.currentTimeMillis()

        if (active.runningSince != null) {

            while (true) {

                now = System.currentTimeMillis()

                delay(500L)
            }
        }
    }

    val elapsedSeconds = active.elapsed(now) / 1000

    val plannedSeconds =
        active.plannedMinutes.toLong() * 60L

    val remaining =
        (plannedSeconds - elapsedSeconds)
            .coerceAtLeast(0L)

    val running = active.runningSince != null

    val overtime = elapsedSeconds > plannedSeconds

    val progress = (
        elapsedSeconds.toFloat() /
        plannedSeconds.coerceAtLeast(1L)
    ).coerceIn(0f, 1f)

    var confirmCancel by remember {
        mutableStateOf(false)
    }

    var confirmFinish by remember {
        mutableStateOf(false)
    }

    Card(
        modifier = Modifier.fillMaxWidth(),

        shape = RoundedCornerShape(18.dp),

        colors = CardDefaults.cardColors(
            containerColor =
                MaterialTheme.colorScheme.primaryContainer,

            contentColor =
                MaterialTheme.colorScheme.onPrimaryContainer
        )
    ) {

        Column(
            modifier = Modifier.padding(16.dp),

            verticalArrangement =
                Arrangement.spacedBy(12.dp),

            horizontalAlignment =
                Alignment.CenterHorizontally
        ) {

            Text(
                if (running)
                    "IN PROGRESS"
                else
                    "PAUSED",

                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (overtime)
                    "+" + formatTimer(
                        elapsedSeconds - plannedSeconds
                    )
                else
                    formatTimer(remaining),

                fontSize = 34.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                if (overtime)
                    "Overtime"
                else if (remaining == 0L)
                    "Planned duration reached"
                else
                    "Remaining focus time",

                fontSize = 12.sp
            )

            LinearProgressIndicator(
                progress = { progress },

                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            )

            Text(
                "Elapsed: ${formatTimer(elapsedSeconds)}",

                fontSize = 13.sp
            )

            Text(
                "Session date: ${active.date}",
                fontSize = 11.sp
            )

            Row(
                modifier = Modifier.fillMaxWidth(),

                horizontalArrangement =
                    Arrangement.spacedBy(8.dp)
            ) {

                OutlinedButton(
                    modifier = Modifier.weight(1f),

                    onClick = {

                        if (running)
                            vm.pauseFocus(task.id)
                        else
                            vm.resumeFocus(task.id)
                    }
                ) {

                    Icon(
                        if (running)
                            Icons.Default.Pause
                        else
                            Icons.Default.PlayArrow,

                        null,

                        modifier = Modifier.size(17.dp)
                    )

                    Spacer(Modifier.width(4.dp))

                    Text(
                        if (running) "Pause"
                        else "Resume"
                    )
                }

                Button(
                    modifier = Modifier.weight(1f),

                    onClick = {
                        confirmFinish = true
                    }
                ) {
                    Text("Finish Task")
                }
            }

            TextButton(
                onClick = {
                    confirmCancel = true
                }
            ) {

                Text(
                    "Cancel Session",

                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }

    if (confirmCancel) {

        AlertDialog(

            onDismissRequest = {
                confirmCancel = false
            },

            title = {
                Text("Cancel focus session?")
            },

            text = {
                Text(
                    "The task will remain pending. " +
                    "This session's time will not be saved."
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {
                        confirmCancel = false
                        vm.cancelFocus(task.id)
                    }
                ) {
                    Text("Cancel Session")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        confirmCancel = false
                    }
                ) {
                    Text("Keep Session")
                }
            }
        )
    }

    if (confirmFinish) {

        AlertDialog(

            onDismissRequest = {
                confirmFinish = false
            },

            title = {
                Text("Finish Task?")
            },

            text = {
                Text(
                    "Mark this task as completed and save your actual focus time?"
                )
            },

            confirmButton = {

                TextButton(
                    onClick = {
                        confirmFinish = false
                        vm.finishFocus(task.id)
                    }
                ) {
                    Text("Finish Task")
                }
            },

            dismissButton = {

                TextButton(
                    onClick = {
                        confirmFinish = false
                    }
                ) {
                    Text("Continue Session")
                }
            }
        )
    }
}
