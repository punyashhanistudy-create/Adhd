package com.focusdrive.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY createdMs DESC LIMIT 500")
    fun observeAll(): Flow<List<SessionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SessionEntity)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM sessions")
    suspend fun clearAll()
}

@Dao
interface EventDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertAll(events: List<EventEntity>)

    @Query("SELECT * FROM events WHERE session_id = :sessionId ORDER BY t_ns ASC")
    suspend fun getForSession(sessionId: String): List<EventEntity>

    @Query("SELECT * FROM events ORDER BY session_id ASC, t_ns ASC")
    suspend fun getAll(): List<EventEntity>

    @Query("DELETE FROM events WHERE session_id = :sessionId")
    suspend fun deleteForSession(sessionId: String)

    @Query("DELETE FROM events")
    suspend fun clearAll()
}

@Dao
interface AuditLogDao {
    @Query("SELECT * FROM audit_log ORDER BY row_id DESC LIMIT 500")
    fun observeAll(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_log ORDER BY row_id DESC LIMIT 500")
    suspend fun getAll(): List<AuditLogEntity>

    @Insert
    suspend fun insert(entity: AuditLogEntity)
}

@Dao
interface TaskDao {
    @Query("SELECT * FROM tasks ORDER BY completed ASC, createdMs DESC")
    fun observeAll(): Flow<List<TaskEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TaskEntity)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY timeOfDay ASC, title ASC")
    fun observeAll(): Flow<List<RoutineEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: RoutineEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDefaults(items: List<RoutineEntity>)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("UPDATE routines SET completedToday = 0")
    suspend fun resetAllToday()
}

@Dao
interface FocusLogDao {
    @Query("SELECT * FROM focus_logs ORDER BY createdMs DESC LIMIT 200")
    fun observeAll(): Flow<List<FocusLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FocusLogEntity)

    @Query("DELETE FROM focus_logs")
    suspend fun clearAll()
}

@Dao
interface ConsentDao {
    @Query("SELECT * FROM consents ORDER BY consentedAtIso DESC")
    fun observeAll(): Flow<List<ConsentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ConsentEntity)

    @Query("DELETE FROM consents")
    suspend fun clearAll()
}

@Dao
interface WorkingMemoryDao {
    @Query("SELECT * FROM wm_summaries ORDER BY createdMs DESC LIMIT 100")
    fun observeAll(): Flow<List<WorkingMemorySummaryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WorkingMemorySummaryEntity)

    @Query("DELETE FROM wm_summaries")
    suspend fun clearAll()
}
