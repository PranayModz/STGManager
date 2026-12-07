
package com.pranay.stgmanager

import android.os.Bundle
import com.pranay.stgmanager.ui.schedule.SmartScheduleScreen
import com.pranay.stgmanager.ui.settings.PersonalSettingsScreen
import com.pranay.stgmanager.ui.home.LiveHomeScreen
import com.pranay.stgmanager.ui.tasks.TaskManagerScreen
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Background: Color
    @Composable get() = MaterialTheme.colorScheme.background
private val CardColor: Color
    @Composable get() = MaterialTheme.colorScheme.surface
private val Purple: Color
    @Composable get() = MaterialTheme.colorScheme.primary
private val Blue: Color
    @Composable get() = MaterialTheme.colorScheme.secondary
private val Muted: Color
    @Composable get() = MaterialTheme.colorScheme.onSurfaceVariant
private val Orange = Color(0xFFFB923C)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // STG_LIVE_THEME_V1

        com.pranay.stgmanager.ui.theme.ThemePreferences.initialize(this)

        setContent {

            val mode by
                com.pranay.stgmanager.ui.theme.ThemePreferences.mode
                    .collectAsState()

            val dark = when (mode) {

                com.pranay.stgmanager.ui.theme.ThemeMode.DARK ->
                    true

                com.pranay.stgmanager.ui.theme.ThemeMode.LIGHT ->
                    false

                com.pranay.stgmanager.ui.theme.ThemeMode.SYSTEM ->
                    androidx.compose.foundation.isSystemInDarkTheme()
            }

            com.pranay.stgmanager.ui.theme.STGManagerTheme(
                darkTheme = dark,
                dynamicColor = false
            ) {

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.onBackground
                ) {

                    STGManagerApp()
                }
            }
        }
    }
}

enum class STGScreen(
    val label: String,
    val icon: ImageVector
) {
    HOME("Home", Icons.Default.Home),
    TASKS("Tasks", Icons.Default.CheckCircle),
    SCHEDULE("Schedule", Icons.Default.DateRange),
    GROWTH("Growth", Icons.AutoMirrored.Filled.TrendingUp),
    SETTINGS("Settings", Icons.Default.Settings)
}

@Composable
fun STGManagerApp() {

    // STG_AUTO_PERMISSION_SETUP_V1

    com.pranay.stgmanager.reminder.AutomaticAlarmPermissionSetup()



    var selectedScreen by rememberSaveable {
        mutableStateOf(STGScreen.HOME.name)
    }

    Scaffold(
        containerColor = Background,

        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp
            ) {
                STGScreen.entries.forEach { screen ->

                    NavigationBarItem(
                        selected = selectedScreen == screen.name,

                        onClick = {
                            selectedScreen = screen.name
                        },

                        icon = {
                            Icon(
                                imageVector = screen.icon,
                                contentDescription = screen.label
                            )
                        },

                        label = {
                            Text(
                                text = screen.label,
                                fontSize = 10.sp
                            )
                        },

                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Purple,
                            selectedTextColor = Purple,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                            unselectedIconColor = Muted,
                            unselectedTextColor = Muted
                        )
                    )
                }
            }
        }
    ) { padding ->

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            Crossfade(
                targetState = selectedScreen,
                animationSpec = tween(250),
                label = "Screen Animation"
            ) { screen ->

                when (screen) {

                    STGScreen.HOME.name -> LiveHomeScreen(
                        onCreateTask = {
                            selectedScreen = STGScreen.TASKS.name
                        }
                    )

                    STGScreen.TASKS.name -> TaskManagerScreen()

                    STGScreen.SCHEDULE.name -> SmartScheduleScreen(
                        onManageTasks = {
                            selectedScreen = STGScreen.TASKS.name
                        }
                    )

                    STGScreen.GROWTH.name -> ModuleScreen(
                        title = "Growth",
                        subtitle = "Become better every day.",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        message = "Complete tasks to track your growth."
                    )

                    STGScreen.SETTINGS.name -> PersonalSettingsScreen()
                }
            }
        }
    }
}

@Composable
fun HomeScreen(onCreateTask: () -> Unit) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        Text(
            text = "STG MANAGER",
            color = Purple,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 2.sp
        )

        Text(
            text = "Hello, Pranay! \uD83D\uDC4B",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = "Small steps. Greater growth.",
            color = Muted,
            fontSize = 14.sp
        )

        ProgressCard()

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StatCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.LocalFireDepartment,
                value = "0 days",
                label = "Streak",
                color = Orange
            )

            StatCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.Timer,
                value = "0 min",
                label = "Focus",
                color = Blue
            )

            StatCard(
                modifier = Modifier.weight(1f),
                icon = Icons.Default.CheckCircle,
                value = "0",
                label = "Tasks",
                color = Purple
            )
        }

        Text(
            text = "Today's Tasks",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(
                containerColor = CardColor
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(26.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Assignment,
                    contentDescription = null,
                    tint = Purple,
                    modifier = Modifier.size(46.dp)
                )

                Text(
                    text = "No tasks yet",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )

                Text(
                    text = "Plan your day and start growing.",
                    color = Muted,
                    fontSize = 13.sp
                )

                Button(
                    onClick = onCreateTask,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF7C3AED),
                        contentColor = Color.White
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null
                    )

                    Spacer(Modifier.width(6.dp))

                    Text("Create Task")
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
fun ProgressCard() {

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primaryContainer,
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Text(
                text = "Today's Progress",
                color = Muted,
                fontSize = 14.sp
            )

            Text(
                text = "0%",
                color = Purple,
                fontSize = 36.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = "0 tasks completed",
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 13.sp
            )

            Text(
                text = "Start building your future.",
                color = Muted,
                fontSize = 11.sp
            )
        }

        Box(
            modifier = Modifier.size(90.dp),
            contentAlignment = Alignment.Center
        ) {

            CircularProgressIndicator(
                progress = { 0f },
                modifier = Modifier.fillMaxSize(),
                color = Purple,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeWidth = 8.dp
            )

            Text(
                text = "0%",
                color = Purple,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun StatCard(
    modifier: Modifier = Modifier,
    icon: ImageVector,
    value: String,
    label: String,
    color: Color
) {

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = CardColor
        )
    ) {

        Column(
            modifier = Modifier.padding(13.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = color,
                modifier = Modifier.size(25.dp)
            )

            Text(
                text = value,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )

            Text(
                text = label,
                fontSize = 12.sp,
                color = Muted
            )
        }
    }
}

@Composable
fun TasksScreen() {

    var selectedTab by rememberSaveable {
        mutableIntStateOf(0)
    }

    val tabs = listOf("Daily", "Weekly", "One-time")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {

        Text(
            text = "My Tasks",
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = "Organize your day. Achieve your goals.",
            color = Muted,
            fontSize = 14.sp
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            tabs.forEachIndexed { index, label ->

                FilterChip(
                    selected = selectedTab == index,

                    onClick = {
                        selectedTab = index
                    },

                    label = {
                        Text(label)
                    },

                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = Purple
                    )
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Assignment,
                    contentDescription = null,
                    tint = Purple,
                    modifier = Modifier.size(64.dp)
                )

                Text(
                    text = "No ${tabs[selectedTab].lowercase()} tasks",
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )

                Text(
                    text = "Task management coming next.",
                    color = Muted
                )
            }
        }
    }
}

@Composable
fun ModuleScreen(
    title: String,
    subtitle: String,
    icon: ImageVector,
    message: String
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {

        Text(
            text = title,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Text(
            text = subtitle,
            fontSize = 14.sp,
            color = Muted
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Purple,
                    modifier = Modifier.size(70.dp)
                )

                Text(
                    text = message,
                    color = Muted,
                    fontSize = 14.sp
                )
            }
        }
    }
}
