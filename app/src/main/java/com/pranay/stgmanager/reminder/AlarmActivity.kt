package com.pranay.stgmanager.reminder

import android.os.Bundle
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

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {

        super.onCreate(savedInstanceState)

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
            AlarmSoundPreferences(this).load()

        setContent {

            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFA78BFA),
                    background = Color(0xFF090C17)
                )
            ) {

                BackHandler {
                    dismissAlarm()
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

                    onOpen = {
                        openManager()
                    }
                )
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
        }

        runCatching {
            startService(stopIntent)
        }

        ReminderNotifications.dismiss(this, taskId)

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

        val compact = maxHeight < 650.dp

        val stopSize = minOf(
            if (compact) 120.dp else 160.dp,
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
                fontSize = if (compact) 48.sp else 64.sp,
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
                    .size(if (compact) 40.dp else 64.dp)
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

            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(30.dp)
            ) {

                Icon(Icons.Default.OpenInNew, null)

                Spacer(Modifier.width(8.dp))

                Text(
                    "Open STG Manager",
                    fontSize = 15.sp
                )
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
