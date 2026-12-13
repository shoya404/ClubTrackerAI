package com.clubtrack.ai.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.clubtrack.ai.data.models.Task
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY id DESC")
    fun getAllTasks(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE status = :status ORDER BY id DESC")
    fun getTasksByStatus(status: String): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE eventId = :eventId ORDER BY id DESC")
    fun getTasksForEvent(eventId: String): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE assignedMemberId = :memberId ORDER BY id DESC")
    fun getTasksForMember(memberId: String): Flow<List<Task>>

    @Query("SELECT COUNT(*) FROM tasks WHERE assignedMemberId = :memberId")
    suspend fun getTaskCountForMember(memberId: String): Int

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'Pending'")
    fun getPendingTaskCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM tasks WHERE status = 'Completed'")
    fun getCompletedTaskCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: Task)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTasks(tasks: List<Task>)

    @Update
    suspend fun updateTask(task: Task)

    @Delete
    suspend fun deleteTask(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteTaskById(id: String)
}
