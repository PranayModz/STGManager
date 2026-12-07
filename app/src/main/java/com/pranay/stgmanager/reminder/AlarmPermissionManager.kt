package com.pranay.stgmanager.reminder

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

object AlarmPermissionManager {

    fun notificationsAllowed(context: Context): Boolean {

        return context.getSystemService(
            NotificationManager::class.java
        ).areNotificationsEnabled()
    }

    fun exactAlarmsAllowed(context: Context): Boolean {

        return ReminderScheduler.hasExactPermission(
            context
        )
    }

    fun fullScreenAllowed(context: Context): Boolean {

        return if (Build.VERSION.SDK_INT >= 34) {

            context.getSystemService(
                NotificationManager::class.java
            ).canUseFullScreenIntent()

        } else true
    }

    fun batteryUnrestricted(context: Context): Boolean {

        return context.getSystemService(
            PowerManager::class.java
        ).isIgnoringBatteryOptimizations(
            context.packageName
        )
    }

    fun packageUri(context: Context): Uri {

        return Uri.parse(
            "package:${context.packageName}"
        )
    }

    fun openSettings(
        context: Context,
        intent: Intent
    ) {

        try {

            context.startActivity(
                intent.addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                )
            )

        } catch (e: Exception) {

            openAppInfo(context)
        }
    }

    fun openAppInfo(context: Context) {

        runCatching {

            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    packageUri(context)
                ).addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK
                )
            )
        }
    }

    fun requestExactAlarm(context: Context) {

        if (Build.VERSION.SDK_INT >= 31) {

            openSettings(
                context,
                Intent(
                    Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                    packageUri(context)
                )
            )
        }
    }

    fun requestFullScreen(context: Context) {

        if (Build.VERSION.SDK_INT >= 34) {

            openSettings(
                context,
                Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    packageUri(context)
                )
            )
        }
    }

    fun requestBatterySettings(context: Context) {

        openSettings(
            context,
            Intent(
                Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS
            )
        )
    }

    fun requestNotificationSettings(context: Context) {

        openSettings(
            context,
            Intent(
                Settings.ACTION_APP_NOTIFICATION_SETTINGS
            ).putExtra(
                Settings.EXTRA_APP_PACKAGE,
                context.packageName
            )
        )
    }

    fun isXiaomiDevice(): Boolean {

        return listOf(
            "xiaomi",
            "redmi",
            "poco"
        ).any {

            Build.MANUFACTURER.contains(
                it,
                ignoreCase = true
            ) ||

            Build.BRAND.contains(
                it,
                ignoreCase = true
            )
        }
    }

    fun requiredPermissionsGranted(
        context: Context
    ): Boolean {

        return notificationsAllowed(context) &&
            exactAlarmsAllowed(context) &&
            fullScreenAllowed(context)
    }
}
