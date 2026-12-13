package com.pranay.stgmanager.data.workspace

import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.SharedPreferences
import com.google.firebase.auth.FirebaseAuth
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.repository.SchedulePreferences
import com.pranay.stgmanager.reminder.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

// The workspace is fixed when a repository, ViewModel or alarm is created.
// Never infer a database from a mutable Firebase user inside a repository.
object Workspace {
    const val GUEST = "guest"
    const val NONE = "none"
    const val EXTRA = "stg_workspace"
    private val switchLock = Mutex()
    private const val PREF = "stg_active_workspace_v1"

    fun accountToken(uid: String): String = "account_" + MessageDigest.getInstance("SHA-256")
        .digest(uid.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }

    fun base(context: Context): Context = if (context is ScopedContext) context.raw else context.applicationContext
    fun token(context: Context): String = (context as? ScopedContext)?.key ?: GUEST
    fun databaseName(context: Context): String = if (token(context) == GUEST) "stg_manager.db" else "stg_${token(context)}.db"
    fun suffix(context: Context): String = if (token(context) == GUEST) "" else "/${token(context)}"
    fun notificationTag(context: Context, id: Long): String = if (token(context) == GUEST) "task_$id" else "task_${token(context)}_$id"

    private fun valid(key: String) = key == GUEST || key.matches(Regex("account_[0-9a-f]{64}"))
    private fun authToken(): String? = runCatching { FirebaseAuth.getInstance().currentUser?.uid?.let(::accountToken) }.getOrNull()
    private fun prefs(context: Context) = base(context).getSharedPreferences(PREF, Context.MODE_PRIVATE)
    private fun saved(context: Context) = prefs(context).getString("active", GUEST) ?: GUEST
    private fun authorized(key: String): Boolean = valid(key) && (authToken() ?: GUEST) == key

    fun scoped(context: Context, key: String): Context {
        require(valid(key)) { "Invalid workspace" }
        return ScopedContext(base(context), key)
    }
    fun activeContext(context: Context): Context? {
        val key = saved(context)
        return if (authorized(key)) scoped(context, key) else null
    }
    fun isActive(context: Context): Boolean = saved(context) == token(context) && authorized(token(context))
    fun fromIntent(context: Context, intent: Intent): Context? {
        val key = intent.getStringExtra(EXTRA) ?: GUEST // Legacy alarms belong to offline mode only.
        if (!valid(key)) return null
        return scoped(context, key).takeIf { isActive(it) }
    }
    fun tag(intent: Intent, context: Context) { intent.putExtra(EXTRA, token(context)) }

    suspend fun activate(context: Context, key: String): Unit = switchLock.withLock {
        withContext(Dispatchers.IO) {
            require(key == NONE || authorized(key)) { "Account changed. Sign in again." }
            val raw = base(context)
            val old = saved(raw)
            if (old != key) {
                synchronized(this@Workspace) {
                    check(prefs(raw).edit().putString("active", NONE).commit())
                    com.pranay.stgmanager.widget.ProgressWidget.clear(raw)
                    raw.stopService(Intent(raw, AlarmPlaybackService::class.java))
                    raw.getSystemService(NotificationManager::class.java).cancelAll()
                }
                if (valid(old)) {
                    // Cancel old OS alarms, but leave the old database and settings intact.
                    val previous = scoped(raw, old)
                    val ids = STGDatabase.getDatabase(previous).taskDao().backupTasks().map { it.id } +
                        previous.getSharedPreferences("stg_pending_snoozes", Context.MODE_PRIVATE).all.keys.mapNotNull { it.toLongOrNull() } +
                        listOf(SleepAlarmScheduler.BEDTIME_ID, SleepAlarmScheduler.WAKEUP_ID)
                    ids.distinct().forEach { ReminderScheduler.cancel(previous, it) }
                }
            }
            if (key == NONE) return@withContext
            synchronized(this@Workspace) {
                check(authorized(key)) { "Account changed. Sign in again." }
                check(prefs(raw).edit().putString("active", key).commit())
            }
            val active = scoped(raw, key)
            // Restore only the selected workspace. Its offline history is never copied.
            val settings = SchedulePreferences(active).settings.first()
            SleepAlarmScheduler.scheduleAll(active, settings)
            STGDatabase.getDatabase(active).taskDao().getActiveTasksNow().forEach {
                if (isActive(active)) ReminderScheduler.scheduleTask(active, it)
            }
            if (isActive(active)) SnoozeScheduler.restore(active)
        }
    }

    private class ScopedContext(val raw: Context, val key: String) : ContextWrapper(raw) {
        override fun getApplicationContext(): Context = this
        override fun getFilesDir(): File = if (key == GUEST) raw.filesDir else File(raw.filesDir, key).apply { mkdirs() }
        override fun getSharedPreferences(name: String, mode: Int): SharedPreferences {
            val scopedName = if (key != GUEST && name in setOf("stg_alarm_sound", "stg_pending_snoozes")) "${name}_$key" else name
            return raw.getSharedPreferences(scopedName, mode)
        }
    }
}
