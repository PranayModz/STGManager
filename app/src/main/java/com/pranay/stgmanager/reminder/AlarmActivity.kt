package com.pranay.stgmanager.reminder

import android.content.Context
import com.pranay.stgmanager.data.workspace.Workspace
import com.pranay.stgmanager.ui.auth.LocalWorkspace

import android.os.Bundle
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.repository.FocusRepository
import java.time.LocalDate
import java.time.LocalTime
import android.os.Build
import android.content.Intent
import android.view.WindowManager
import android.app.KeyguardManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

class AlarmActivity : ComponentActivity() {

    private var taskId = -1L
    private lateinit var workspace: Context

    // STG_ALARM_FOCUS_V1

    private var actionBusy by mutableStateOf(false)

    private var actionMessage by mutableStateOf("")
    private var showReschedule by mutableStateOf(false)

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)
        workspace = Workspace.fromIntent(this, intent) ?: run { finish(); return }

        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )

        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        WindowCompat.setDecorFitsSystemWindows(
            window,
            false
        )

        val controller = WindowInsetsControllerCompat(
            window,
            window.decorView
        )

        controller.hide(
            WindowInsetsCompat.Type.systemBars()
        )

        controller.systemBarsBehavior =
            WindowInsetsControllerCompat
                .BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE

        taskId = intent.getLongExtra("task_id", -1L)

        val title = intent.getStringExtra("title")
            ?: "Task Reminder"

        val category = intent.getStringExtra("category")
            ?: "Personal"

        val sound =
            AlarmSoundPreferences(workspace).load()

        setContent {
            CompositionLocalProvider(LocalWorkspace provides workspace) {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFA78BFA),
                    background = Color(0xFF090C17)
                )
            ) {

                BackHandler {
                    dismissAlarm()
                }

                if (showReschedule) {
                    com.pranay.stgmanager.ui.tasks.TaskRescheduleDialog(
                        taskId = taskId,
                        onDismiss = { showReschedule = false },
                        onSaved = { showReschedule = false; dismissAlarm() }
                    )
                }
                CompactAlarmScreen(
                    title = title,
                    category = category,

                    tone = when (sound.mode) {
                        "custom" -> sound.audioName
                        "silent" -> "Silent Reminder"
                        else -> "Default Alarm"
                    },

                    onStop = {
                        dismissAlarm()
                    },

                    showTaskActions = taskId > 0 &&
                        !SleepAlarmScheduler.isSleepAlarm(taskId),

                    actionBusy = actionBusy,

                    actionMessage = actionMessage,

                    onStartTask = {
                        runAlarmAction()
                    },

                    onSnooze = { minutes ->
                        runAlarmAction(minutes)
                    },

                    onReschedule = {
                        val date = runCatching {
                            LocalDateTime.parse(intent.getStringExtra("occurrence")).toLocalDate()
                        }.getOrNull()
                        if (date == LocalDate.now()) showReschedule = true
                        else actionMessage = "Open Tasks to change a regular time."
                    },
                    onOpen = {
                        openManager()
                    }
                )
            }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (::workspace.isInitialized && !Workspace.isActive(workspace)) finish()
    }

    private fun runAlarmAction(minutes: Int? = null) {

        if (!Workspace.isActive(workspace)) { finish(); return }
        if (actionBusy || SleepAlarmScheduler.isSleepAlarm(taskId)) {
            return
        }

        actionBusy = true
        actionMessage = ""

        lifecycleScope.launch {

            try {

                val occurrence = LocalDateTime.parse(
                    intent.getStringExtra("occurrence")
                )

                val database =
                    STGDatabase.getDatabase(workspace)

                val dao = database.taskDao()

                val task = requireNotNull(
                    dao.getActiveTask(taskId)
                ) {
                    "Task is no longer available."
                }

                check(task.reminderEnabled) {
                    "This task alarm is disabled."
                }

                check(
                    task.isScheduledOn(occurrence.toLocalDate()) &&
                    LocalTime.parse(com.pranay.stgmanager.scheduler.TaskTimes.time(
                        task, occurrence.toLocalDate(), dao.getTimeChanges(taskId)
                    )) == occurrence.toLocalTime()
                ) {
                    "This reminder is no longer valid."
                }

                check(
                    dao.completionCount(
                        taskId,
                        occurrence.toLocalDate().toString()
                    ) == 0
                ) {
                    "This task is already completed."
                }

                if (minutes != null) {

                    SnoozeScheduler.schedule(
                        workspace,
                        taskId,
                        occurrence.toString(),
                        minutes
                    )

                    dismissAlarm()

                } else {

                    check(
                        occurrence.toLocalDate() == LocalDate.now()
                    ) {
                        "This reminder belongs to an earlier day."
                    }

                    FocusRepository(database).start(taskId)

                    SnoozeScheduler.cancel(
                        workspace,
                        taskId
                    )

                    openManager()
                }

            } catch (e: Exception) {

                if (e is kotlinx.coroutines.CancellationException)
                    throw e

                actionMessage =
                    e.message ?: "Unable to perform alarm action."

            } finally {

                actionBusy = false
            }
        }
    }

    private fun stopAlarm() {

        val stopIntent = Intent(
            this,
            AlarmPlaybackService::class.java
        ).apply {

            action = "STG_STOP_PLAYBACK"
            putExtra("task_id", taskId)
            Workspace.tag(this, workspace)
        }

        runCatching {
            startService(stopIntent)
        }

        ReminderNotifications.dismiss(workspace, taskId)

        window.clearFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
    }

    private fun dismissAlarm() {

        stopAlarm()
        finish()
    }

    private fun openManager() {

        stopAlarm()

        val keyguard = getSystemService(
            KeyguardManager::class.java
        )

        fun launchManager() {

            startActivity(
                Intent(
                    this,
                    com.pranay.stgmanager.MainActivity::class.java
                ).addFlags(
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            )

            finish()
        }

        if (
            Build.VERSION.SDK_INT >= 26 &&
            keyguard.isKeyguardLocked
        ) {

            keyguard.requestDismissKeyguard(
                this,
                object : KeyguardManager.KeyguardDismissCallback() {

                    override fun onDismissSucceeded() {
                        launchManager()
                    }

                    override fun onDismissCancelled() {
                        finish()
                    }

                    override fun onDismissError() {
                        finish()
                    }
                }
            )

        } else if (!keyguard.isKeyguardLocked) {

            launchManager()

        } else {

            finish()
        }
    }
}

@Composable
private fun CompactAlarmScreen(
    title: String,
    category: String,
    tone: String,
    onStop: () -> Unit,
    showTaskActions: Boolean,
    actionBusy: Boolean,
    actionMessage: String,
    onStartTask: () -> Unit,
    onSnooze: (Int) -> Unit,
    onReschedule: () -> Unit,
    onOpen: () -> Unit
) {

    var now by remember {
        mutableStateOf(LocalDateTime.now())
    }

    LaunchedEffect(Unit) {

        while (true) {
            now = LocalDateTime.now()
            delay(1000)
        }
    }

    val transition = rememberInfiniteTransition(
        label = "Alarm Pulse"
    )

    val pulse by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "Pulse"
    )

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF090C17),
                        Color(0xFF211932),
                        Color(0xFF090C17)
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 24.dp)
    ) {

        val compact = maxHeight < 780.dp

        val stopSize = minOf(
            if (compact) 112.dp else 150.dp,
            maxHeight * 0.25f,
            maxWidth * 0.6f
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Spacer(Modifier.weight(0.4f))

            Text(
                "STG MANAGER",
                color = Color(0xFFA78BFA),
                fontSize = 12.sp,
                letterSpacing = 4.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(Modifier.height(10.dp))

            Text(
                now.format(
                    DateTimeFormatter.ofPattern(
                        "EEEE, d MMMM",
                        Locale.ENGLISH
                    )
                ),
                color = Color(0xFF9CA3AF),
                fontSize = 14.sp
            )

            Text(
                now.format(
                    DateTimeFormatter.ofPattern(
                        "hh:mm",
                        Locale.ENGLISH
                    )
                ),
                fontSize = if (compact) 40.sp else 60.sp,
                color = Color.White,
                fontWeight = FontWeight.Light
            )

            Text(
                now.format(
                    DateTimeFormatter.ofPattern(
                        "a",
                        Locale.ENGLISH
                    )
                ),
                fontSize = 16.sp,
                color = Color(0xFFC4B5FD)
            )

            Spacer(Modifier.weight(0.5f))

            Icon(
                Icons.Default.Alarm,
                contentDescription = "Ringing Alarm",
                tint = Color(0xFFA78BFA),
                modifier = Modifier
                    .size(if (compact) 30.dp else 48.dp)
                    .scale(pulse)
            )

            Spacer(Modifier.height(8.dp))

            Text(
                title,
                color = Color.White,
                fontSize = if (compact) 22.sp else 28.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                category,
                color = Color(0xFF9CA3AF),
                fontSize = 13.sp
            )

            Text(
                tone,
                color = Color(0xFFC4B5FD),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(Modifier.weight(1f))

            // Large central STOP button.

            Button(
                onClick = onStop,
                modifier = Modifier.size(stopSize),
                shape = CircleShape,
                contentPadding = PaddingValues(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFE5484D),
                    contentColor = Color.White
                )
            ) {

                Column(
                    horizontalAlignment =
                        Alignment.CenterHorizontally,
                    verticalArrangement =
                        Arrangement.Center
                ) {

                    Icon(
                        Icons.Default.Stop,
                        contentDescription = null,
                        modifier = Modifier.size(
                            if (compact) 36.dp else 48.dp
                        )
                    )

                    Text(
                        "STOP",
                        fontSize = if (compact) 22.sp else 28.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                "Tap to stop alarm",
                color = Color(0xFF9CA3AF),
                fontSize = 12.sp
            )

            Spacer(Modifier.weight(1f))

            // STG_ALARM_ACTIONS_UI_V1

            if (showTaskActions) {

                Button(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),

                    enabled = !actionBusy,

                    onClick = onStartTask,

                    shape = RoundedCornerShape(16.dp),

                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7C3AED),
                        contentColor = Color.White
                    )
                ) {

                    Icon(
                        Icons.Default.PlayArrow,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(8.dp))

                    Text(
                        if (actionBusy)
                            "Please wait..."
                        else
                            "START TASK",

                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(Modifier.height(8.dp))

                Text(
                    "Snooze alarm",

                    color = Color(0xFFC4B5FD),

                    fontSize = 12.sp
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),

                    horizontalArrangement =
                        Arrangement.spacedBy(6.dp)
                ) {

                    listOf(5, 10, 15).forEach { minutes ->

                        OutlinedButton(
                            modifier = Modifier.weight(1f),

                            enabled = !actionBusy,

                            contentPadding =
                                PaddingValues(4.dp),

                            onClick = {
                                onSnooze(minutes)
                            }
                        ) {

                            Text(
                                "$minutes min",

                                fontSize = 12.sp,

                                color = Color(0xFFC4B5FD)
                            )
                        }
                    }
                }

                if (actionMessage.isNotBlank()) {

                    Text(
                        actionMessage,

                        color = Color(0xFFF87171),

                        fontSize = 12.sp,

                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(8.dp))
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showTaskActions) {
                    OutlinedButton(modifier = Modifier.weight(1f), enabled = !actionBusy, onClick = onReschedule,
                        contentPadding = PaddingValues(4.dp)) {
                        Text("Reschedule", fontSize = 12.sp)
                    }
                }
                OutlinedButton(modifier = Modifier.weight(1f), enabled = !actionBusy, onClick = onOpen,
                    contentPadding = PaddingValues(4.dp)) {
                    Text("Open App", fontSize = 12.sp)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
