package com.pranay.stgmanager.data.cloud

import android.content.Context
import androidx.room.withTransaction
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.model.*
import com.pranay.stgmanager.data.workspace.Workspace
import com.pranay.stgmanager.reminder.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val MAX_ROWS = 100000
private const val MAX_BYTES = 700000
private val syncLock = Mutex()

private fun JSONObject.stringValue(key: String): String = get(key) as? String ?: error("Invalid $key")
private fun JSONObject.boolValue(key: String): Boolean = get(key) as? Boolean ?: error("Invalid $key")
private fun JSONObject.longValue(key: String): Long = when (val value = get(key)) {
    is Int -> value.toLong()
    is Long -> value
    else -> error("Invalid $key")
}
private fun JSONObject.intValue(key: String): Int = longValue(key).also {
    require(it in Int.MIN_VALUE.toLong()..Int.MAX_VALUE.toLong())
}.toInt()
private fun <T> JSONArray.rows(parse: (JSONObject) -> T): List<T> {
    require(length() <= MAX_ROWS) { "Backup has too many records." }
    return List(length()) { parse(getJSONObject(it)) }
}

private fun TaskEntity.json() = JSONObject().apply {
    put("id", id)
    put("title", title)
    put("category", category)
    put("type", type)
    put("priority", priority)
    put("startTime", startTime)
    put("durationMinutes", durationMinutes)
    put("scheduledDate", scheduledDate)
    put("weekdays", weekdays)
    put("reminderEnabled", reminderEnabled)
    put("notes", notes)
    put("archived", archived)
    put("createdAt", createdAt)
}

private fun JSONObject.toTaskEntity() = TaskEntity(
    id = longValue("id"),
    title = stringValue("title"),
    category = stringValue("category"),
    type = stringValue("type"),
    priority = stringValue("priority"),
    startTime = stringValue("startTime"),
    durationMinutes = intValue("durationMinutes"),
    scheduledDate = stringValue("scheduledDate"),
    weekdays = stringValue("weekdays"),
    reminderEnabled = boolValue("reminderEnabled"),
    notes = stringValue("notes"),
    archived = boolValue("archived"),
    createdAt = longValue("createdAt")
)

private fun TaskCompletion.json() = JSONObject().apply {
    put("taskId", taskId)
    put("date", date)
    put("completedAt", completedAt)
    put("durationMinutes", durationMinutes)
    put("category", category)
    put("actualFocusSeconds", actualFocusSeconds ?: JSONObject.NULL)
}

private fun JSONObject.toTaskCompletion() = TaskCompletion(
    taskId = longValue("taskId"),
    date = stringValue("date"),
    completedAt = longValue("completedAt"),
    durationMinutes = intValue("durationMinutes"),
    category = stringValue("category"),
    actualFocusSeconds = if (isNull("actualFocusSeconds")) null else longValue("actualFocusSeconds")
)

private fun TaskTimeChange.json() = JSONObject().apply {
    put("taskId", taskId)
    put("date", date)
    put("newTime", newTime)
}

private fun JSONObject.toTaskTimeChange() = TaskTimeChange(
    taskId = longValue("taskId"),
    date = stringValue("date"),
    newTime = stringValue("newTime")
)


private data class Rows(val tasks: List<TaskEntity>, val completions: List<TaskCompletion>, val times: List<TaskTimeChange>) {
    fun empty() = tasks.isEmpty() && completions.isEmpty() && times.isEmpty()
    fun encode() = JSONObject().apply {
        put("version", 1)
        put("tasks", JSONArray(tasks.sortedBy { it.id }.map { it.json() }))
        put("completions", JSONArray(completions.sortedWith(compareBy({ it.taskId }, { it.date })).map { it.json() }))
        put("times", JSONArray(times.sortedWith(compareBy({ it.taskId }, { it.date })).map { it.json() }))
    }.toString().also { require(it.toByteArray(Charsets.UTF_8).size <= MAX_BYTES) { "Cloud storage limit reached. Use local backup." } }
}
private fun decode(text: String): Rows {
    require(text.toByteArray(Charsets.UTF_8).size <= MAX_BYTES)
    val o = JSONObject(text)
    require(o.intValue("version") == 1)
    val rows = Rows(o.getJSONArray("tasks").rows { it.toTaskEntity() }, o.getJSONArray("completions").rows { it.toTaskCompletion() }, o.getJSONArray("times").rows { it.toTaskTimeChange() })
    val ids = rows.tasks.map { it.id }.toSet()
    require(ids.size == rows.tasks.size)
    rows.tasks.forEach {
        require(it.id > 0 && !SleepAlarmScheduler.isSleepAlarm(it.id) && it.title.isNotBlank() && it.durationMinutes > 0)
        require(it.type in listOf("Daily", "Weekly", "One-time"))
        LocalDate.parse(it.scheduledDate); LocalTime.parse(it.startTime)
        if (it.type == "Weekly") require(it.weekdays.split(",").all { day -> (day.toIntOrNull() ?: 0) in 1..7 })
    }
    require(rows.completions.distinctBy { it.taskId to it.date }.size == rows.completions.size)
    rows.completions.forEach { require(it.taskId in ids && it.durationMinutes > 0 && (it.actualFocusSeconds ?: 0) >= 0); LocalDate.parse(it.date) }
    require(rows.times.distinctBy { it.taskId to it.date }.size == rows.times.size)
    rows.times.forEach { require(it.taskId in ids); LocalDate.parse(it.date); LocalTime.parse(it.newTime) }
    return rows
}
private fun digest(text: String) = java.security.MessageDigest.getInstance("SHA-256").digest(text.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it.toInt() and 255) }
private suspend fun <T> Task<T>.resultAwait(): T = suspendCancellableCoroutine { continuation ->
    addOnCompleteListener { task ->
        if (task.isCanceled) continuation.cancel()
        else if (task.isSuccessful) continuation.resume(task.result)
        else continuation.resumeWithException(task.exception ?: IllegalStateException("Cloud request failed"))
    }
}

class CloudSync(private val context: Context, private val uid: String) {
    private val db = STGDatabase.getDatabase(context)
    private val dao = db.taskDao()
    private val prefs = Workspace.base(context).getSharedPreferences("stg_cloud_${Workspace.accountToken(uid)}", Context.MODE_PRIVATE)
    private fun authorized() = Workspace.token(context) == Workspace.accountToken(uid) && Workspace.isActive(context) && FirebaseAuth.getInstance().currentUser?.uid == uid
    private suspend fun rows() = Rows(dao.backupTasks(), dao.backupCompletions(), dao.getAllTimeChanges())
    suspend fun sync(): String = syncLock.withLock {
        withContext(Dispatchers.IO) {
            check(authorized())
            val local = db.withTransaction { if (dao.getFocusSession() != null) null else rows() } ?: return@withContext "Sync paused during focus session"
            val payload = local.encode()
            val localHash = digest(payload)
            val base = prefs.getString("last_hash", null)
            val ref = FirebaseFirestore.getInstance().collection("users").document(uid).collection("sync").document("snapshot")
            val snap = ref.get(Source.SERVER).resultAwait()
            check(authorized())
            val remote = if (snap.exists()) requireNotNull(snap.getString("payload")) else null
            val remoteHash = remote?.let(::digest)
            if (remoteHash == localHash) {
                check(prefs.edit().putString("last_hash", localHash).commit())
                return@withContext "Synced"
            }
            val upload = if (base == null) remote == null else remoteHash == base
            val download = remote != null && (if (base == null) local.empty() else localHash == base)
            if (upload) {
                val written = FirebaseFirestore.getInstance().runTransaction { tx ->
                    check(authorized())
                    val current = tx.get(ref)
                    val currentPayload = if (current.exists()) requireNotNull(current.getString("payload")) else null
                    if (currentPayload != remote) false else {
                        tx.set(ref, mapOf("version" to 1, "payload" to payload))
                        true
                    }
                }.resultAwait()
                check(authorized())
                if (!written) return@withContext "Cloud changed. Retrying sync."
                check(prefs.edit().putString("last_hash", localHash).commit())
                return@withContext "Synced"
            }
            if (!download) return@withContext "Sync conflict: both copies retained. Use local backup before resolving."
            val incoming = decode(requireNotNull(remote))
            require(incoming.encode() == remote) { "Unsupported cloud snapshot" }
            val applied = db.withTransaction {
                if (!authorized() || dao.getFocusSession() != null || rows().encode() != payload) false else {
                    dao.backupClearTimes(); dao.backupClearCompletions(); dao.backupClearTasks()
                    dao.backupInsertTasks(incoming.tasks); dao.backupInsertCompletions(incoming.completions); dao.backupInsertTimes(incoming.times)
                    true
                }
            }
            if (!applied) return@withContext "Local data changed. Retrying sync."
            check(prefs.edit().putString("last_hash", requireNotNull(remoteHash)).commit())
            if (authorized()) {
                (local.tasks.map { it.id } + incoming.tasks.map { it.id }).distinct().forEach { id ->
                    ReminderScheduler.cancel(context, id); ReminderNotifications.dismiss(context, id)
                }
                incoming.tasks.filter { !it.archived && it.reminderEnabled }.forEach { if (authorized()) ReminderScheduler.scheduleTask(context, it) }
            }
            "Synced"
        }
    }
}
