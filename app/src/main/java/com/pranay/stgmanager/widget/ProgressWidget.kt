package com.pranay.stgmanager.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.pranay.stgmanager.MainActivity
import com.pranay.stgmanager.R
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.workspace.Workspace
import com.pranay.stgmanager.scheduler.TaskTimes
import com.pranay.stgmanager.utils.TimeUtils
import kotlinx.coroutines.*
import java.time.LocalDate
import java.time.LocalTime

class ProgressWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == REFRESH || intent.action == Intent.ACTION_DATE_CHANGED ||
            intent.action == Intent.ACTION_TIME_CHANGED || intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try { withTimeout(8000L) { refresh(context) } }
                catch (_: Exception) { }
                finally { pending.finish() }
            }
        }
    }
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { withTimeout(8000L) { refresh(context) } }
            catch (_: Exception) { }
            finally { pending.finish() }
        }
    }
    companion object {
        private const val REFRESH = "com.pranay.stgmanager.WIDGET_REFRESH"
        private fun component(context: Context) = ComponentName(context, ProgressWidget::class.java)
        fun installed(context: Context): Boolean = AppWidgetManager.getInstance(context).getAppWidgetIds(component(context)).isNotEmpty()
        private fun views(context: Context): RemoteViews = RemoteViews(context.packageName, R.layout.stg_progress_widget).apply {
            val open = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            setOnClickPendingIntent(R.id.widget_open, PendingIntent.getActivity(context, 901, open, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
            val update = Intent(context, ProgressWidget::class.java).setAction(REFRESH)
            setOnClickPendingIntent(R.id.widget_refresh, PendingIntent.getBroadcast(context, 902, update, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE))
        }
        fun clear(context: Context) {
            val raw = Workspace.base(context)
            if (!installed(raw)) return
            val v = views(raw)
            v.setTextViewText(R.id.widget_summary, "Open STG Manager")
            v.setTextViewText(R.id.widget_streak, "")
            v.setTextViewText(R.id.widget_next, "No active workspace")
            v.setProgressBar(R.id.widget_progress, 100, 0, false)
            AppWidgetManager.getInstance(raw).updateAppWidget(component(raw), v)
        }
        suspend fun refresh(context: Context) = withContext(Dispatchers.IO) {
            val raw = Workspace.base(context)
            if (!installed(raw)) return@withContext
            val active = Workspace.activeContext(raw)
            if (active == null || (Workspace.token(active) == Workspace.GUEST && !raw.getSharedPreferences("stg_account_mode", Context.MODE_PRIVATE).getBoolean("offline", false))) {
                synchronized(Workspace) { clear(raw) }
                return@withContext
            }
            val dao = STGDatabase.getDatabase(active).taskDao()
            val today = LocalDate.now()
            val tasks = dao.getActiveTasksNow().filter { it.isScheduledOn(today) }
            val history = dao.backupCompletions()
            val changes = dao.getAllTimeChanges()
            val done = history.filter { it.date == today.toString() }.map { it.taskId }.toSet()
            val all = tasks.map { it.id }.toSet() + done
            val percent = if (all.isEmpty()) 0 else done.size * 100 / all.size
            val days = history.map { it.date }.toSet()
            var day = if (today.toString() in days) today else today.minusDays(1)
            var streak = 0
            while (day.toString() in days) { streak++; day = day.minusDays(1) }
            val next = tasks.filter { it.id !in done }.map { TaskTimes.time(it, today, changes) }
                .filter { LocalTime.parse(it) >= LocalTime.now() }.minOrNull()
            synchronized(Workspace) {
                if (!Workspace.isActive(active)) return@synchronized
                val v = views(raw)
                v.setTextViewText(R.id.widget_summary, "${done.size} of ${all.size} tasks completed ($percent%)")
                v.setTextViewText(R.id.widget_streak, "$streak-day streak | ${all.size - done.size} remaining")
                v.setTextViewText(R.id.widget_next, next?.let { "Next task: ${TimeUtils.formatTime(it)}" } ?: "No upcoming task today")
                v.setProgressBar(R.id.widget_progress, 100, percent, false)
                AppWidgetManager.getInstance(raw).updateAppWidget(component(raw), v)
            }
        }
    }
}
