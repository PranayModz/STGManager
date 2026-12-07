package com.pranay.stgmanager.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AppearanceSettingsCard() {

    val context = LocalContext.current

    val mode by ThemePreferences.mode.collectAsState()

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor =
                MaterialTheme.colorScheme.surface
        )
    ) {

        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement =
                Arrangement.spacedBy(16.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    Icons.Default.Palette,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp)
                )

                Spacer(Modifier.width(12.dp))

                Column {

                    Text(
                        "Appearance",
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Text(
                        "Personalize your app theme",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement =
                    Arrangement.spacedBy(12.dp)
            ) {

                ThemePreview(
                    modifier = Modifier.weight(1f),
                    mode = ThemeMode.LIGHT,
                    selected = mode == ThemeMode.LIGHT,
                    onClick = {

                        ThemePreferences.setMode(
                            context,
                            ThemeMode.LIGHT
                        )
                    }
                )

                ThemePreview(
                    modifier = Modifier.weight(1f),
                    mode = ThemeMode.DARK,
                    selected = mode == ThemeMode.DARK,
                    onClick = {

                        ThemePreferences.setMode(
                            context,
                            ThemeMode.DARK
                        )
                    }
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {

                        ThemePreferences.setMode(
                            context,
                            ThemeMode.SYSTEM
                        )
                    },

                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    Icons.Default.SettingsBrightness,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )

                Spacer(Modifier.width(12.dp))

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    Text(
                        "System Default",
                        fontWeight = FontWeight.Medium
                    )

                    Text(
                        "Follow your phone's appearance",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                RadioButton(
                    selected = mode == ThemeMode.SYSTEM,

                    onClick = {

                        ThemePreferences.setMode(
                            context,
                            ThemeMode.SYSTEM
                        )
                    }
                )
            }

            Text(
                "Active: ${mode.label}",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun ThemePreview(
    modifier: Modifier,
    mode: ThemeMode,
    selected: Boolean,
    onClick: () -> Unit
) {

    val dark = mode == ThemeMode.DARK

    val background = if (dark)
        Color(0xFF0B0E18)
    else
        Color(0xFFF5F6FA)

    val surface = if (dark)
        Color(0xFF292C40)
    else
        Color.White

    val foreground = if (dark)
        Color(0xFFF3F4F6)
    else
        Color(0xFF151827)

    Column(
        modifier = modifier
            .border(
                width = if (selected) 2.dp else 1.dp,

                color = if (selected)
                    MaterialTheme.colorScheme.primary
                else
                    MaterialTheme.colorScheme.outline,

                shape = RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick)
            .padding(10.dp),

        horizontalAlignment =
            Alignment.CenterHorizontally,

        verticalArrangement =
            Arrangement.spacedBy(8.dp)
    ) {

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    background,
                    RoundedCornerShape(12.dp)
                )
                .padding(10.dp),

            verticalArrangement =
                Arrangement.spacedBy(6.dp)
        ) {

            Row(
                verticalAlignment =
                    Alignment.CenterVertically
            ) {

                Icon(
                    if (dark)
                        Icons.Default.DarkMode
                    else
                        Icons.Default.LightMode,

                    contentDescription = null,

                    tint = if (dark)
                        Color(0xFFA78BFA)
                    else
                        Color(0xFFD97706),

                    modifier = Modifier.size(22.dp)
                )

                Spacer(Modifier.weight(1f))

                if (selected) {

                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "Selected",
                        tint = Color(0xFF8B5CF6),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp)
                    .background(
                        Color(0xFF8B5CF6).copy(alpha = 0.4f),
                        RoundedCornerShape(7.dp)
                    )
            )

            repeat(2) {

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            surface,
                            RoundedCornerShape(6.dp)
                        )
                        .padding(7.dp),

                    verticalArrangement =
                        Arrangement.spacedBy(5.dp)
                ) {

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(4.dp)
                            .background(
                                foreground.copy(alpha = 0.6f)
                            )
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.9f)
                            .height(3.dp)
                            .background(
                                foreground.copy(alpha = 0.25f)
                            )
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .background(
                        Color(0xFF8B5CF6),
                        RoundedCornerShape(5.dp)
                    )
            )
        }

        Text(
            mode.label,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
