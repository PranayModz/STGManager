package com.pranay.stgmanager.ui.components

import android.app.TimePickerDialog
import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.pranay.stgmanager.utils.TimeUtils
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun ClockField(
    label: String,
    time: String,
    onSelected: (String) -> Unit
) {

    val context = LocalContext.current
    val parsed = LocalTime.parse(time)

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        Text(label)

        OutlinedButton(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        onSelected(
                            LocalTime.of(hour, minute).format(
                                DateTimeFormatter.ofPattern(
                                    "HH:mm", Locale.ROOT
                                )
                            )
                        )
                    },
                    parsed.hour,
                    parsed.minute,
                    false
                ).show()
            }
        ) {

            Icon(Icons.Default.Schedule, null)

            Spacer(Modifier.width(10.dp))

            Text(TimeUtils.formatTime(time))
        }
    }
}

@Composable
fun CalendarField(
    label: String,
    date: String,
    onSelected: (String) -> Unit
) {

    val context = LocalContext.current

    val parsed = runCatching {
        LocalDate.parse(date)
    }.getOrDefault(LocalDate.now())

    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {

        Text(label)

        OutlinedButton(
            modifier = Modifier.fillMaxWidth().height(52.dp),
            onClick = {
                DatePickerDialog(
                    context,
                    { _, year, month, day ->
                        onSelected(
                            LocalDate.of(
                                year, month + 1, day
                            ).toString()
                        )
                    },
                    parsed.year,
                    parsed.monthValue - 1,
                    parsed.dayOfMonth
                ).show()
            }
        ) {

            Icon(Icons.Default.DateRange, null)

            Spacer(Modifier.width(10.dp))

            Text(
                parsed.format(
                    DateTimeFormatter.ofPattern(
                        "dd MMM yyyy", Locale.ENGLISH
                    )
                )
            )
        }
    }
}
