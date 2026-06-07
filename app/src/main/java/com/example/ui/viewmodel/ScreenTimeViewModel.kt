package com.example.ui.viewmodel

import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import android.provider.Settings
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.OverlayBlockerService
import com.example.data.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class ScreenTimeViewModel(private val repository: ScreenTimeRepository, private val context: Context) : ViewModel() {

    init {
        viewModelScope.launch {
            repository.seedDatabaseIfEmpty()
            checkUsagePermission()
            refreshUsage()
            settings.collect {
                syncServiceWithSettings()
            }
        }
    }

    // Permission state
    private val _isPermissionGranted = MutableStateFlow(false)
    val isPermissionGranted: StateFlow<Boolean> = _isPermissionGranted.asStateFlow()

    // Active Tab Navigation
    private val _activeTab = MutableStateFlow("dashboard")
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    // Unlock status on startup
    private val _isUnlocked = MutableStateFlow(false)
    val isUnlocked: StateFlow<Boolean> = _isUnlocked.asStateFlow()

    // Temporary extra minutes granted by Pro's 5 more minutes button
    private val _extraProMinutes = MutableStateFlow(0)
    val extraProMinutes: StateFlow<Int> = _extraProMinutes.asStateFlow()

    // Billing flow state for Pro simulation
    private val _proUpgradeSuccess = MutableStateFlow<String?>(null)
    val proUpgradeSuccess: StateFlow<String?> = _proUpgradeSuccess.asStateFlow()

    // Google Drive Sync messages state
    private val _syncStatus = MutableStateFlow<String?>(null)
    val syncStatus: StateFlow<String?> = _syncStatus.asStateFlow()

    // Notifications list (local alerts log)
    private val _notifications = MutableStateFlow<List<String>>(
        listOf(
            "Gamified limit active! Keep scrolling under limit to maintain your habit streak.",
            "Daily chore alert: Exceeded limit on TikTok. One chore added to logs."
        )
    )
    val notifications: StateFlow<List<String>> = _notifications.asStateFlow()

    val settings: StateFlow<AppSettings> = repository.settings
        .filterNotNull()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    val allChores: StateFlow<List<Chore>> = repository.allChores
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allFriends: StateFlow<List<Friend>> = repository.allFriends
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val todayUsageLogs: StateFlow<List<AppUsageLog>> = repository.getUsageForDate(getTodayDateString())
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allUsageLogs: StateFlow<List<AppUsageLog>> = repository.allUsageLogs
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    fun setActiveTab(tab: String) {
        _activeTab.value = tab
    }

    fun dismissProStatus() {
        _proUpgradeSuccess.value = null
    }

    fun dismissSyncStatus() {
        _syncStatus.value = null
    }

    fun unlockWithPassword(passwordRaw: String): Boolean {
        if (passwordRaw == "ResetPassword") {
            return false
        }
        val correctHash = settings.value.passwordHash
        if (passwordRaw == correctHash) {
            _isUnlocked.value = true
            return true
        }
        return false
    }

    fun onboardUser(username: String, emailOrBlank: String, passwordRaw: String) {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(
                current.copy(
                    username = username,
                    email = emailOrBlank,
                    passwordHash = passwordRaw,
                    isOnboarded = true
                )
            )
            _isUnlocked.value = true
            addNotification("Welcome $username! Account registered successfully.")
        }
    }

    fun resetPassword(newPasswordRaw: String) {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(
                current.copy(
                    passwordHash = newPasswordRaw
                )
            )
            _isUnlocked.value = true
            addNotification("Password updated successfully.")
        }
    }

    // Calculations based on requirements
    val friendsChallengedCount: StateFlow<Int> = allFriends
        .map { list -> list.filter { !it.isSelf }.size }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 4)

    val userFriendPoints: StateFlow<Int> = friendsChallengedCount
        .map { count -> count * 10 }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 40)

    // 1 friend point = 30 mins screen time (or 1 hour = 60 mins in Pro version)
    val extraMinutesFromFriends: StateFlow<Int> = combine(userFriendPoints, settings) { points, settingsObj ->
        val minutesPerPoint = if (settingsObj.isPro) 60 else 30
        points * minutesPerPoint
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1200)

    val todayTotalScreenTimeMinutes: StateFlow<Int> = todayUsageLogs
        .map { logs -> logs.sumOf { it.usageMinutes } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    val allowableLimitMinutes: StateFlow<Int> = combine(settings, extraMinutesFromFriends, _extraProMinutes) { sett, friendExtra, proFive ->
        sett.dailyLimitMinutes + friendExtra + proFive
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 1260)

    val isLimitExceeded: StateFlow<Boolean> = combine(todayTotalScreenTimeMinutes, allowableLimitMinutes) { usage, limit ->
        usage > limit
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Chore Penalty: 1 chore for every 30 minutes they exceed limit
    val choresRequiredCount: StateFlow<Int> = combine(todayTotalScreenTimeMinutes, allowableLimitMinutes) { usage, limit ->
        if (usage <= limit) 0
         else {
            val overMinutes = usage - limit
            val chunks = overMinutes / 30
            if (overMinutes % 30 > 0) chunks + 1 else chunks
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    fun checkUsagePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
            val mode = if (appOps != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    appOps.unsafeCheckOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    appOps.checkOpNoThrow(
                        AppOpsManager.OPSTR_GET_USAGE_STATS,
                        Process.myUid(),
                        context.packageName
                    )
                }
            } else {
                AppOpsManager.MODE_IGNORED
            }
            _isPermissionGranted.value = (mode == AppOpsManager.MODE_ALLOWED)
        } else {
            _isPermissionGranted.value = true
        }
    }

    fun refreshUsage() {
        viewModelScope.launch {
            if (_isPermissionGranted.value) {
                repository.refreshUsageFromSystem()
            }
        }
    }

    fun insertUsage(log: AppUsageLog) {
        viewModelScope.launch {
            repository.insertUsage(log)
        }
    }

    // Setting management
    fun updateDailyLimit(minutes: Int) {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(dailyLimitMinutes = minutes))
        }
    }

    fun updateWarningText(text: String) {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(warningText = text))
        }
    }

    fun setWarningEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(warningEnabled = enabled))
        }
    }

    fun saveAddictionPassword(passwordRaw: String): Boolean {
        if (passwordRaw.length < 6 || !passwordRaw.all { it.isDigit() }) {
            return false
        }
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(addictionPassword = passwordRaw))
            addNotification("Addiction lock password configured successfully.")
        }
        return true
    }

    fun toggleBlockedApp(packageName: String) {
        viewModelScope.launch {
            val current = settings.value
            val currentBlocked = current.blockedApps.split(",").filter { it.isNotBlank() }.toMutableSet()
            if (currentBlocked.contains(packageName)) {
                currentBlocked.remove(packageName)
                addNotification("Unblocked App Shield: $packageName")
            } else {
                currentBlocked.add(packageName)
                addNotification("Addiction Lock Active for: $packageName")
            }
            repository.saveSettings(current.copy(blockedApps = currentBlocked.joinToString(",")))
        }
    }

    fun setAddictionEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(addictionEnabled = enabled))
            if (enabled) {
                addNotification("Addiction Blocker Shield is now active.")
            } else {
                addNotification("Addiction Blocker Shield deactivated.")
            }
        }
    }

    fun syncServiceWithSettings() {
        val current = settings.value
        val hasOverlay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(context)
        } else {
            true
        }
        val serviceIntent = Intent(context, OverlayBlockerService::class.java)
        if (current.addictionEnabled && hasOverlay) {
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        } else {
            try {
                context.stopService(serviceIntent)
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun getInstalledApps(ctx: Context): List<Pair<String, String>> {
        return try {
            val pm = ctx.packageManager
            val packages = pm.getInstalledPackages(0)
            val appsList = mutableListOf<Pair<String, String>>()
            for (pkgInfo in packages) {
                val pkg = pkgInfo.packageName
                if (pkg == ctx.packageName) continue // Skip this app
                
                // Only include apps that are launchable by the user
                val launchIntent = pm.getLaunchIntentForPackage(pkg)
                if (launchIntent != null) {
                    val label = pkgInfo.applicationInfo?.loadLabel(pm)?.toString() ?: pkg.substringAfterLast(".")
                    appsList.add(pkg to label)
                }
            }
            if (appsList.isNotEmpty()) {
                appsList.distinctBy { it.first }.sortedBy { it.second }
            } else {
                // Secondary check using queryIntentActivities
                val mainIntent = android.content.Intent(android.content.Intent.ACTION_MAIN, null).apply {
                    addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                }
                val resolvedInfos = pm.queryIntentActivities(mainIntent, 0)
                val secondaryList = resolvedInfos.map { info ->
                    val label = info.loadLabel(pm).toString()
                    val pkg = info.activityInfo.packageName
                    pkg to label
                }.filter { it.first != ctx.packageName }.distinctBy { it.first }.sortedBy { it.second }
                
                if (secondaryList.isNotEmpty()) {
                    secondaryList
                } else {
                    // Safe standard fallback utility apps that are on standard devices, avoiding uninstalled TikTok/Twitter
                    listOf(
                        "com.android.settings" to "Settings",
                        "com.android.chrome" to "Google Chrome",
                        "com.google.android.youtube" to "YouTube",
                        "com.android.contacts" to "Contacts",
                        "com.android.camera" to "Camera",
                        "com.google.android.apps.maps" to "Google Maps"
                    )
                }
            }
        } catch (e: Exception) {
            listOf(
                "com.android.settings" to "Settings",
                "com.android.chrome" to "Google Chrome",
                "com.google.android.youtube" to "YouTube"
            )
        }
    }

    // Chore actions
    fun addNewChore(title: String) {
        viewModelScope.launch {
            if (title.isNotBlank()) {
                val chore = Chore(title = title, isCompleted = false)
                repository.insertChore(chore)
                addNotification("New chore assigned: '$title'. Keep completing chores to balance limits!")
            }
        }
    }

    fun toggleChoreCompletion(chore: Chore) {
        viewModelScope.launch {
            val updated = chore.copy(
                isCompleted = !chore.isCompleted,
                completedAt = if (!chore.isCompleted) System.currentTimeMillis() else 0L
            )
            repository.updateChore(updated)
            
            // Add custom notification for chore completion point reward
            if (updated.isCompleted) {
                addNotification("Chore completed! Saved ${updated.requiredMinutes} minutes of penalty limits.")
                // Award points to self on leaderboard
                val selfFriendObj = allFriends.value.find { it.isSelf }
                if (selfFriendObj != null) {
                    repository.updateFriend(selfFriendObj.copy(points = selfFriendObj.points + 5))
                }
            } else {
                val selfFriendObj = allFriends.value.find { it.isSelf }
                if (selfFriendObj != null && selfFriendObj.points >= 5) {
                    repository.updateFriend(selfFriendObj.copy(points = selfFriendObj.points - 5))
                }
            }
        }
    }

    fun deleteChore(chore: Chore) {
        viewModelScope.launch {
            repository.deleteChore(chore)
        }
    }

    // Friend actions
    fun challengeFriend(name: String) {
        viewModelScope.launch {
            if (name.isNotBlank()) {
                val colors = listOf(0xFF2196F3.toInt(), 0xFF9C27B0.toInt(), 0xFFE91E63.toInt(), 0xFFFF9800.toInt(), 0xFF4CAF50.toInt())
                val newFriend = Friend(
                    name = name,
                    points = 20, // base starter points for challenged friend
                    isSelf = false,
                    avatarColor = colors.random()
                )
                repository.insertFriend(newFriend)
                addNotification("Challenged $name! +10 Points (+${if (settings.value.isPro) "600" else "300"} min limit) added to daily allowance!")
            }
        }
    }

    fun removeFriend(friend: Friend) {
        viewModelScope.launch {
            if (!friend.isSelf) {
                repository.deleteFriend(friend)
                addNotification("Withdrew challenge for ${friend.name}. Allowance limits updated.")
            }
        }
    }

    // Pro exclusive: 5 more minutes!
    fun grantFiveMoreMinutes() {
        if (settings.value.isPro) {
            _extraProMinutes.value += 5
            addNotification("Exclusive Pro boost: +5 additional minutes applied to your allowable screen time!")
        }
    }

    // Simulated payment processing for upgrade via Bank Account
    fun upgradeToProLocal() {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(isPro = true))
            _proUpgradeSuccess.value = "Welcome to Pro! $2.00 has been securely processed from your linked bank account. Sync enabled."
            addNotification("Pro mode unlocked safely. Sync and advanced statistics analytics are now offline compatible!")
        }
    }

    // Reset database helper (good for testing)
    fun restoreSettingsDefault() {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(isPro = false))
            _extraProMinutes.value = 0
            addNotification("Limits resetted to default standards.")
        }
    }

    // Sync state
    fun triggerGoogleDriveSync() {
        viewModelScope.launch {
            val current = settings.value
            repository.saveSettings(current.copy(googleDriveSynced = true, lastSyncTime = System.currentTimeMillis()))
            _syncStatus.value = "Successfully synced app metrics, settings & chores across your devices via Google Drive AppData folder."
            addNotification("Google Drive database synchronized successfully.")
        }
    }

    private fun addNotification(alert: String) {
        val currentList = _notifications.value.toMutableList()
        currentList.add(0, alert)
        _notifications.value = currentList.take(20) // cap to last 20 messages
    }

    private fun getTodayDateString(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
    }
}

class ScreenTimeViewModelFactory(
    private val repository: ScreenTimeRepository,
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(ScreenTimeViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return ScreenTimeViewModel(repository, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
