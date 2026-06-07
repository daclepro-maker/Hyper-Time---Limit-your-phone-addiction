package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "app_usage")
data class AppUsageLog(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val packageName: String,
    val appName: String,
    val usageMinutes: Int,
    val dateStr: String, // format "yyyy-MM-dd"
    val lastUpdated: Long = System.currentTimeMillis()
)

@Entity(tableName = "chores")
data class Chore(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val isCompleted: Boolean = false,
    val completedAt: Long = 0L,
    val requiredMinutes: Int = 30 // each chore compensates for 30 minutes over limit
)

@Entity(tableName = "friends")
data class Friend(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val points: Int,
    val isSelf: Boolean = false,
    val avatarColor: Int = 0xFF2196F3.toInt()
)

@Entity(tableName = "settings")
data class AppSettings(
    @PrimaryKey val id: Int = 1,
    val dailyLimitMinutes: Int = 60,
    val isPro: Boolean = false,
    val googleDriveSynced: Boolean = false,
    val warningText: String = "Exceeded daily screen limit! Complete chores or challenge friends to earn points and stay on the phone.",
    val warningEnabled: Boolean = true,
    val lastSyncTime: Long = 0L,
    val username: String = "",
    val email: String = "",
    val passwordHash: String = "",
    val isOnboarded: Boolean = false,
    val blockedApps: String = "",
    val addictionPassword: String = "",
    val addictionEnabled: Boolean = false
)
