package com.pranay.stgmanager.data.backup

import com.pranay.stgmanager.data.workspace.Workspace

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.room.withTransaction
import com.pranay.stgmanager.data.local.STGDatabase
import com.pranay.stgmanager.data.model.*
import com.pranay.stgmanager.data.repository.SchedulePreferences
import com.pranay.stgmanager.data.repository.SleepSettings
import com.pranay.stgmanager.reminder.*
import com.pranay.stgmanager.ui.theme.ThemeMode
import com.pranay.stgmanager.ui.theme.ThemePreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

private const val MAX_JSON = 16 * 1024 * 1024
private const val MAX_AUDIO = 30 * 1024 * 1024
private const val MAX_ROWS = 100000
private val backupLock = Mutex()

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
private fun InputStream.readLimited(max: Int): ByteArray {
    val result = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = read(buffer)
        if (count < 0) break
        require(count <= max - result.size()) { "Backup file is too large." }
        result.write(buffer, 0, count)
    }
    return result.toByteArray()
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

private fun SleepSettings.json() = JSONObject().apply {
    put("enabled", enabled)
    put("sleepTime", sleepTime)
    put("wakeTime", wakeTime)
}

private fun JSONObject.toSleepSettings() = SleepSettings(
    enabled = boolValue("enabled"),
    sleepTime = stringValue("sleepTime"),
    wakeTime = stringValue("wakeTime")
)

private fun AlarmSoundSettings.json() = JSONObject().apply {
    put("mode", mode)
    put("audioName", audioName)
    put("volume", volume)
    put("vibration", vibration)
}

private fun JSONObject.toAlarmSoundSettings() = AlarmSoundSettings(
    mode = stringValue("mode"),
    audioName = stringValue("audioName"),
    volume = intValue("volume"),
    vibration = boolValue("vibration")
)

internal data class BackupData(
    val tasks: List<TaskEntity>,
    val completions: List<TaskCompletion>,
    val changes: List<TaskTimeChange>,
    val sleep: SleepSettings,
    val theme: ThemeMode,
    val sound: AlarmSoundSettings,
    val audio: ByteArray?
)

internal class LocalBackup(context: Context) {
    private val app = context.applicationContext
    private val db = STGDatabase.getDatabase(app)
    private val dao = db.taskDao()
    private val sleepPrefs = SchedulePreferences(app)
    private val soundPrefs = AlarmSoundPreferences(app)

    private fun ensureIdle(session: FocusSession?) {
        check(session == null) { "Finish or cancel your focus task first." }
    }

    private fun validate(data: BackupData) {
        val ids = data.tasks.map { it.id }.toSet()
        require(ids.size == data.tasks.size) { "Duplicate tasks in backup." }
        for (task in data.tasks) {
            require(task.id > 0 && !SleepAlarmScheduler.isSleepAlarm(task.id))
            require(task.title.isNotBlank() && task.durationMinutes > 0)
            require(task.type in listOf("Daily", "Weekly", "One-time"))
            LocalDate.parse(task.scheduledDate)
            LocalTime.parse(task.startTime)
            if (task.type == "Weekly") require(task.weekdays.split(",").all { (it.toIntOrNull() ?: 0) in 1..7 })
        }
        require(data.completions.distinctBy { it.taskId to it.date }.size == data.completions.size)
        data.completions.forEach {
            require(it.taskId in ids && it.durationMinutes > 0)
            require(it.actualFocusSeconds == null || it.actualFocusSeconds >= 0)
            LocalDate.parse(it.date)
        }
        require(data.changes.distinctBy { it.taskId to it.date }.size == data.changes.size)
        data.changes.forEach {
            require(it.taskId in ids)
            LocalDate.parse(it.date)
            LocalTime.parse(it.newTime)
        }
        require(LocalTime.parse(data.sleep.sleepTime) != LocalTime.parse(data.sleep.wakeTime))
        require(data.sound.mode in listOf("default", "custom", "silent"))
        require(data.sound.volume in 0..100)
        if (data.sound.mode == "custom") require(data.audio != null) { "Custom alarm audio is missing." }
        if (data.audio != null) require(data.audio.isNotEmpty() && data.audio.size <= MAX_AUDIO)
    }

    private suspend fun snapshot(): BackupData {
        val rows = db.withTransaction {
            ensureIdle(dao.getFocusSession())
            Triple(dao.backupTasks(), dao.backupCompletions(), dao.getAllTimeChanges())
        }
        val sound = soundPrefs.load()
        val audio = if (sound.audioPath.isNotBlank()) {
            val file = File(sound.audioPath).canonicalFile
            val folder = File(app.filesDir, "alarm_tones").canonicalFile
            if (file.parentFile == folder && file.isFile) file.inputStream().use { it.readLimited(MAX_AUDIO) }
            else null
        } else null
        return BackupData(rows.first, rows.second, rows.third, sleepPrefs.settings.first(),
            ThemePreferences.mode.value, sound.copy(audioPath = ""), audio).also { validate(it) }
    }

    private fun write(data: BackupData, output: java.io.OutputStream) {
        val json = JSONObject().apply {
            put("format", "STGManager")
            put("version", 1)
            put("tasks", JSONArray(data.tasks.map { it.json() }))
            put("completions", JSONArray(data.completions.map { it.json() }))
            put("timeChanges", JSONArray(data.changes.map { it.json() }))
            put("sleep", data.sleep.json())
            put("theme", data.theme.name)
            put("sound", data.sound.json())
        }.toString().toByteArray(Charsets.UTF_8)
        require(json.size <= MAX_JSON) { "Task history is too large for this backup version." }
        ZipOutputStream(output).use { zip ->
            zip.putNextEntry(ZipEntry("data.json"))
            zip.write(json)
            zip.closeEntry()
            data.audio?.let {
                zip.putNextEntry(ZipEntry("alarm.audio"))
                zip.write(it)
                zip.closeEntry()
            }
        }
    }

    suspend fun create(uri: Uri) = backupLock.withLock {
        withContext(Dispatchers.IO) {
            val data = snapshot()
            // Generate a complete ZIP before writing to the selected document.
            val temp = File.createTempFile("stg-backup-", ".zip", app.cacheDir)
            try {
                temp.outputStream().use { write(data, it) }
                requireNotNull(app.contentResolver.openOutputStream(uri, "wt")) {
                    "Cannot open backup destination."
                }.use { output -> temp.inputStream().use { it.copyTo(output) } }
            } finally { temp.delete() }
        }
    }

    suspend fun read(uri: Uri): BackupData = withContext(Dispatchers.IO) {
        var json: ByteArray? = null
        var audio: ByteArray? = null
        val input = requireNotNull(app.contentResolver.openInputStream(uri)) { "Cannot open backup." }
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                require(!entry.isDirectory) { "Invalid backup entry." }
                when (entry.name) {
                    "data.json" -> { require(json == null); json = zip.readLimited(MAX_JSON) }
                    "alarm.audio" -> { require(audio == null); audio = zip.readLimited(MAX_AUDIO) }
                    else -> error("Not an STG Manager backup.")
                }
                zip.closeEntry()
            }
        }
        val obj = JSONObject(requireNotNull(json) { "Backup data is missing." }.toString(Charsets.UTF_8))
        require(obj.stringValue("format") == "STGManager" && obj.intValue("version") == 1) {
            "Unsupported backup format."
        }
        BackupData(
            obj.getJSONArray("tasks").rows { it.toTaskEntity() },
            obj.getJSONArray("completions").rows { it.toTaskCompletion() },
            obj.getJSONArray("timeChanges").rows { it.toTaskTimeChange() },
            obj.getJSONObject("sleep").toSleepSettings(),
            ThemeMode.valueOf(obj.stringValue("theme")),
            obj.getJSONObject("sound").toAlarmSoundSettings(),
            audio
        ).also { validate(it) }
    }

    suspend fun restore(data: BackupData): String = backupLock.withLock {
        // Once confirmed, finish or roll back even if the Settings screen is recreated.
        withContext(Dispatchers.IO + NonCancellable) {
            validate(data)
            ensureIdle(dao.getFocusSession())
            val previous = snapshot()
            // Keep an internal recovery copy before replacing data.
            val recovery = File(app.filesDir, "stg_before_restore.zip")
            val temp = File.createTempFile("stg-recovery-", ".zip", app.filesDir)
            try {
                temp.outputStream().use { write(previous, it) }
                check(temp.renameTo(recovery)) { "Cannot save recovery backup." }
            } finally { temp.delete() }
            val oldSound = soundPrefs.load()
            var newAudio: File? = null
            var settingsTouched = false
            try {
                data.audio?.let { bytes ->
                    val folder = File(app.filesDir, "alarm_tones").apply { mkdirs() }
                    newAudio = File(folder, UUID.randomUUID().toString() + ".audio")
                    requireNotNull(newAudio).writeBytes(bytes)
                }
                db.withTransaction {
                    ensureIdle(dao.getFocusSession())
                    dao.backupClearTimes()
                    dao.backupClearCompletions()
                    dao.backupClearTasks()
                    dao.backupInsertTasks(data.tasks)
                    dao.backupInsertCompletions(data.completions)
                    dao.backupInsertTimes(data.changes)
                    settingsTouched = true
                    sleepPrefs.save(data.sleep, scheduleAlarms = false)
                    soundPrefs.save(data.sound.copy(audioPath = newAudio?.absolutePath.orEmpty()))
                    ThemePreferences.setMode(app, data.theme)
                }
            } catch (e: Exception) {
                if (settingsTouched) {
                    val rollbackErrors = listOf(
                        runCatching { sleepPrefs.save(previous.sleep, scheduleAlarms = false) },
                        runCatching { soundPrefs.save(oldSound) },
                        runCatching { ThemePreferences.setMode(app, previous.theme) }
                    )
                    if (rollbackErrors.any { it.isFailure }) {
                        throw IllegalStateException("Restore failed; settings recovery incomplete. Previous backup is saved internally.", e)
                    }
                }
                newAudio?.delete()
                throw e
            }
            var warning = false
            fun attempt(action: () -> Unit) { if (runCatching(action).isFailure) warning = true }
            val oldIds = previous.tasks.map { it.id }
            val newIds = data.tasks.map { it.id }
            val snoozeIds = app.getSharedPreferences("stg_pending_snoozes", Context.MODE_PRIVATE)
                .all.keys.mapNotNull { it.toLongOrNull() }
            attempt { if (Workspace.isActive(app)) app.stopService(Intent(app, AlarmPlaybackService::class.java)) }
            (oldIds + newIds + snoozeIds + listOf(SleepAlarmScheduler.BEDTIME_ID, SleepAlarmScheduler.WAKEUP_ID))
                .distinct().forEach { id ->
                    attempt { ReminderScheduler.cancel(app, id) }
                    attempt { ReminderNotifications.dismiss(app, id) }
                }
            attempt { SleepAlarmScheduler.scheduleAll(app, data.sleep) }
            data.tasks.filter { !it.archived && it.reminderEnabled }.forEach {
                try { ReminderScheduler.scheduleTask(app, it) } catch (_: Exception) { warning = true }
            }
            if (warning) "Data restored. Some alarms could not be updated; check Alarm Settings."
            else if (!ReminderScheduler.hasExactPermission(app)) "Data restored. Allow exact alarms for precise reminders."
            else "Backup restored successfully."
        }
    }
}
