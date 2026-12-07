package com.pranay.stgmanager.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.pranay.stgmanager.data.model.TaskEntity
import com.pranay.stgmanager.data.model.TaskCompletion

@Database(
    entities = [
        TaskEntity::class,
        TaskCompletion::class
    ],
    version = 1,
    exportSchema = false
)
abstract class STGDatabase : RoomDatabase() {

    abstract fun taskDao(): TaskDao

    companion object {

        @Volatile
        private var INSTANCE: STGDatabase? = null

        fun getDatabase(context: Context): STGDatabase {

            return INSTANCE ?: synchronized(this) {

                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    STGDatabase::class.java,
                    "stg_manager.db"
                ).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}