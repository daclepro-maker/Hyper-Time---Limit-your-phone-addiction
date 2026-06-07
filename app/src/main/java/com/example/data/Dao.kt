package com.example.data

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface AppUsageDao {
    @Query("SELECT * FROM app_usage WHERE dateStr = :dateStr ORDER BY usageMinutes DESC")
    fun getUsageForDate(dateStr: String): Flow<List<AppUsageLog>>

    @Query("SELECT * FROM app_usage ORDER BY dateStr DESC, usageMinutes DESC")
    fun getAllUsageLogs(): Flow<List<AppUsageLog>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUsage(log: AppUsageLog)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllUsage(logs: List<AppUsageLog>)

    @Query("DELETE FROM app_usage")
    suspend fun clearAll()
}

@Dao
interface ChoreDao {
    @Query("SELECT * FROM chores ORDER BY isCompleted ASC, id DESC")
    fun getAllChores(): Flow<List<Chore>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertChore(chore: Chore)

    @Update
    suspend fun updateChore(chore: Chore)

    @Delete
    suspend fun deleteChore(chore: Chore)

    @Query("DELETE FROM chores")
    suspend fun clearAll()
}

@Dao
interface FriendDao {
    @Query("SELECT * FROM friends ORDER BY points DESC, name ASC")
    fun getAllFriends(): Flow<List<Friend>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFriend(friend: Friend)

    @Update
    suspend fun updateFriend(friend: Friend)

    @Delete
    suspend fun deleteFriend(friend: Friend)

    @Query("DELETE FROM friends")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    fun getSettingsFlow(): Flow<AppSettings?>

    @Query("SELECT * FROM settings WHERE id = 1 LIMIT 1")
    suspend fun getSettings(): AppSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettings(settings: AppSettings)
}
