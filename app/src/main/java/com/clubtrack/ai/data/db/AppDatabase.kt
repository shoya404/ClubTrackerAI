package com.clubtrack.ai.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.clubtrack.ai.data.dao.EventDao
import com.clubtrack.ai.data.dao.MemberDao
import com.clubtrack.ai.data.dao.TaskDao
import com.clubtrack.ai.data.dao.UserDao
import com.clubtrack.ai.data.models.Club
import com.clubtrack.ai.data.models.Event
import com.clubtrack.ai.data.models.Member
import com.clubtrack.ai.data.models.Task
import com.clubtrack.ai.data.models.User

@Database(
    entities = [Member::class, Event::class, Task::class, User::class, Club::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun memberDao(): MemberDao
    abstract fun eventDao(): EventDao
    abstract fun taskDao(): TaskDao
    abstract fun userDao(): UserDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "clubtrack_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
