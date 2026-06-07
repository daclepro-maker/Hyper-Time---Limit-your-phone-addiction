package com.example.data

import android.annotation.SuppressLint
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.*

class ScreenTimeRepository(private val db: AppDatabase, private val context: Context) {
    val usageDao = db.usageDao()
    val choreDao = db.choreDao()
    val friendDao = db.friendDao()
    val settingsDao = db.settingsDao()

    val allUsageLogs: Flow<List<AppUsageLog>> = usageDao.getAllUsageLogs()
    val allChores: Flow<List<Chore>> = choreDao.getAllChores()
    val allFriends: Flow<List<Friend>> = friendDao.getAllFriends()
    val settings: Flow<AppSettings?> = settingsDao.getSettingsFlow()

    fun getUsageForDate(dateStr: String): Flow<List<AppUsageLog>> = usageDao.getUsageForDate(dateStr)

    suspend fun insertUsage(log: AppUsageLog) = usageDao.insertUsage(log)
    suspend fun insertChore(chore: Chore) = choreDao.insertChore(chore)
    suspend fun updateChore(chore: Chore) = choreDao.updateChore(chore)
    suspend fun deleteChore(chore: Chore) = choreDao.deleteChore(chore)

    suspend fun insertFriend(friend: Friend) = friendDao.insertFriend(friend)
    suspend fun updateFriend(friend: Friend) = friendDao.updateFriend(friend)
    suspend fun deleteFriend(friend: Friend) = friendDao.deleteFriend(friend)

    suspend fun saveSettings(settings: AppSettings) = settingsDao.insertSettings(settings)

    suspend fun getOrInitializeSettings(): AppSettings {
        var current = settingsDao.getSettings()
        if (current == null) {
            current = AppSettings()
            settingsDao.insertSettings(current)
        }
        return current
    }

    suspend fun seedDatabaseIfEmpty() {
        // 1. Seed settings
        getOrInitializeSettings()

        // 2. Seed default chores
        val currentChores = choreDao.getAllChores().firstOrNull()
        if (currentChores.isNullOrEmpty()) {
            val defaultChores = listOf(
                Chore(title = "Read 10 pages of a book", isCompleted = false, requiredMinutes = 30),
                Chore(title = "Do 20 daily pushups", isCompleted = false, requiredMinutes = 30),
                Chore(title = "Clean raw kitchen counters", isCompleted = false, requiredMinutes = 30),
                Chore(title = "Take out recycling and trash", isCompleted = true, completedAt = System.currentTimeMillis() - 3600000, requiredMinutes = 30),
                Chore(title = "Walk outdoors for 15 minutes", isCompleted = false, requiredMinutes = 30)
            )
            for (chore in defaultChores) {
                choreDao.insertChore(chore)
            }
        }

        // 3. Seed friends leaderboard
        val currentFriends = friendDao.getAllFriends().firstOrNull()
        if (currentFriends.isNullOrEmpty()) {
            val defaultFriends = listOf(
                Friend(name = "Alex (Champion)", points = 110, isSelf = false, avatarColor = 0xFF4CAF50.toInt()),
                Friend(name = "You (Self)", points = 40, isSelf = true, avatarColor = 0xFF2196F3.toInt()),
                Friend(name = "Sarah Miller", points = 80, isSelf = false, avatarColor = 0xFFE91E63.toInt()),
                Friend(name = "Michael Jordan", points = 60, isSelf = false, avatarColor = 0xFFFF9800.toInt()),
                Friend(name = "Taylor Swift", points = 20, isSelf = false, avatarColor = 0xFF9C27B0.toInt())
            )
            for (friend in defaultFriends) {
                friendDao.insertFriend(friend)
            }
        }

        // 4. Seed default usage stats for this week
        val currentUsage = usageDao.getAllUsageLogs().firstOrNull()
        if (currentUsage.isNullOrEmpty()) {
            val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val calendar = Calendar.getInstance()
            
            // Seed stats for the last 7 days
            for (i in 0 until 7) {
                val dateStr = sdf.format(calendar.time)
                
                // standard apps
                val factor = 1.0 - (i * 0.05) // slight trend variance
                val logs = listOf(
                    AppUsageLog(packageName = "com.zhiliaoapp.musically", appName = "TikTok", usageMinutes = (55 * factor).toInt(), dateStr = dateStr),
                    AppUsageLog(packageName = "com.google.android.youtube", appName = "YouTube", usageMinutes = (45 * factor).toInt(), dateStr = dateStr),
                    AppUsageLog(packageName = "com.instagram.android", appName = "Instagram", usageMinutes = (35 * factor).toInt(), dateStr = dateStr),
                    AppUsageLog(packageName = "com.twitter.android", appName = "X (Twitter)", usageMinutes = (20 * factor).toInt(), dateStr = dateStr),
                    AppUsageLog(packageName = "com.whatsapp", appName = "WhatsApp", usageMinutes = (15 * factor).toInt(), dateStr = dateStr),
                    AppUsageLog(packageName = "com.android.chrome", appName = "Google Chrome", usageMinutes = (10 * factor).toInt(), dateStr = dateStr)
                )
                usageDao.insertAllUsage(logs)
                calendar.add(Calendar.DAY_OF_YEAR, -1)
            }
        }
    }

    @SuppressLint("QueryPermissionsNeeded")
    suspend fun refreshUsageFromSystem() {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            if (usageStatsManager != null) {
                val packageManager = context.packageManager
                val gatheredLogs = mutableListOf<AppUsageLog>()
                
                // Query real statistics day-by-day for the last 7 days to replace mock history
                for (dayIdx in 0 until 7) {
                    val calStart = Calendar.getInstance()
                    calStart.add(Calendar.DAY_OF_YEAR, -dayIdx)
                    calStart.set(Calendar.HOUR_OF_DAY, 0)
                    calStart.set(Calendar.MINUTE, 0)
                    calStart.set(Calendar.SECOND, 0)
                    calStart.set(Calendar.MILLISECOND, 0)
                    val startTime = calStart.timeInMillis

                    val calEnd = Calendar.getInstance()
                    calEnd.add(Calendar.DAY_OF_YEAR, -dayIdx)
                    calEnd.set(Calendar.HOUR_OF_DAY, 23)
                    calEnd.set(Calendar.MINUTE, 59)
                    calEnd.set(Calendar.SECOND, 59)
                    calEnd.set(Calendar.MILLISECOND, 999)
                    val endTime = if (dayIdx == 0) System.currentTimeMillis() else calEnd.timeInMillis

                    val dateStr = sdf.format(calStart.time)
                    
                    val stats = usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startTime, endTime)
                    if (stats != null && stats.isNotEmpty()) {
                        val filteredStats = stats.filter { it.totalTimeInForeground > 15000 } // > 15 seconds
                        for (stat in filteredStats) {
                            val packageName = stat.packageName
                            // Skip system applications/packages that aren't user-facing
                            if (packageName.startsWith("android") || 
                                packageName.contains("launcher") || 
                                packageName == context.packageName || 
                                packageName.startsWith("com.android.systemui")) {
                                continue
                            }

                            val appLabel = try {
                                val appInfo = packageManager.getApplicationInfo(packageName, 0)
                                packageManager.getApplicationLabel(appInfo).toString()
                            } catch (e: Exception) {
                                packageName.substringAfterLast(".")
                            }

                            val totalMinutes = (stat.totalTimeInForeground / (1000 * 60)).toInt()
                            if (totalMinutes > 0) {
                                gatheredLogs.add(
                                    AppUsageLog(
                                        packageName = packageName,
                                        appName = appLabel,
                                        usageMinutes = totalMinutes,
                                        dateStr = dateStr,
                                        lastUpdated = System.currentTimeMillis()
                                    )
                                )
                            }
                        }
                    }
                }

                // Delete any mock logs entirely so we use 100% genuine device telemetry
                usageDao.clearAll()
                if (gatheredLogs.isNotEmpty()) {
                    usageDao.insertAllUsage(gatheredLogs)
                }
            }
        }
    }
}
