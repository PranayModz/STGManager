package com.pranay.stgmanager.data.local

import com.pranay.stgmanager.data.workspace.Workspace

import android.content.Context
import com.pranay.stgmanager.data.model.TaskTimeChange
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.pranay.stgmanager.data.model.FocusSession
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskCompletion

@Database(
    entities = [
        TaskEntity::class,
        TaskCompletion::class,
        FocusSession::class,
        TaskTimeChange::class
    ],
    version = 3,
    exportSchema = false
)
abstract class STGDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao

    companion object {
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS task_time_changes (
                        taskId INTEGER NOT NULL,
                        date TEXT NOT NULL,
                        newTime TEXT NOT NULL,
                        PRIMARY KEY(taskId, date)
                    )
                """.trimIndent())
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {

            override fun migrate(db: SupportSQLiteDatabase) {

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS focus_sessions (
                        id INTEGER NOT NULL PRIMARY KEY,
                        taskId INTEGER NOT NULL,
                        date TEXT NOT NULL,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        plannedMinutes INTEGER NOT NULL,
                        elapsedMillis INTEGER NOT NULL,
                        runningSince INTEGER
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    "ALTER TABLE task_completions ADD COLUMN actualFocusSeconds INTEGER"
                )
            }
        }

        private val databases = mutableMapOf<String, STGDatabase>()

        @Synchronized
        fun getDatabase(context: Context): STGDatabase {
            val name = Workspace.databaseName(context)
            return databases.getOrPut(name) {
                Room.databaseBuilder(Workspace.base(context), STGDatabase::class.java, name)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
            }
        }

        fun getAccountDatabase(context: Context, userId: String): STGDatabase {
            require(com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid == userId)
            return getDatabase(Workspace.scoped(context, Workspace.accountToken(userId)))
        }
    }
}
