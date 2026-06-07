package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.app.usage.UsageStatsManager
import android.app.usage.UsageEvents
import androidx.core.app.NotificationCompat
import com.example.data.AppDatabase
import kotlinx.coroutines.*

class OverlayBlockerService : Service() {

    private val job = SupervisorJob()
    private val scope = CoroutineScope(Dispatchers.Main + job)
    
    private var windowManager: WindowManager? = null
    private var overlayLayout: View? = null
    private var isOverlayAdded = false
    private var currentBlockedPackageName: String? = null
    
    private var checkRunning = true

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        val notification = createNotification()
        startForeground(1209, notification)
        startMonitoring()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                "overlay_guard_channel",
                "Hyper-Time Shield active",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Monitors background application lockout rules"
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, "overlay_guard_channel")
            .setContentTitle("Addiction Blocker Shield Active")
            .setContentText("Monitoring configured software scroll limits...")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun startMonitoring() {
        scope.launch(Dispatchers.Default) {
            val database = AppDatabase.getDatabase(this@OverlayBlockerService)
            val homePackages = getHomePackages()
            
            while (checkRunning) {
                try {
                    val settings = database.settingsDao().getSettings()
                    if (settings != null && settings.addictionEnabled && settings.addictionPassword.isNotEmpty()) {
                        val activePkg = getForegroundPackageName(this@OverlayBlockerService)
                        
                        if (activePkg != null && activePkg != packageName && !homePackages.contains(activePkg)) {
                            val blockedSet = settings.blockedApps.split(",").filter { it.isNotBlank() }.toSet()
                            if (blockedSet.contains(activePkg)) {
                                withContext(Dispatchers.Main) {
                                    showOverlay(activePkg)
                                }
                            } else {
                                withContext(Dispatchers.Main) {
                                    hideOverlay()
                                }
                            }
                        } else {
                            withContext(Dispatchers.Main) {
                                hideOverlay()
                            }
                        }
                    } else {
                        withContext(Dispatchers.Main) {
                            hideOverlay()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
                delay(1000)
            }
        }
    }

    private fun getForegroundPackageName(context: Context): String? {
        val usageStatsManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return null
        val endTime = System.currentTimeMillis()
        val startTime = endTime - 15000
        var topPackage: String? = null
        
        val usageEvents = usageStatsManager.queryEvents(startTime, endTime)
        if (usageEvents != null) {
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND) {
                    topPackage = event.packageName
                }
            }
        }
        return topPackage
    }

    private fun getHomePackages(): Set<String> {
        val packages = mutableSetOf<String>()
        try {
            val intent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
            }
            val resolveInfos = packageManager.queryIntentActivities(intent, 0)
            for (info in resolveInfos) {
                packages.add(info.activityInfo.packageName)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        packages.add("com.google.android.apps.nexuslauncher")
        packages.add("com.android.launcher")
        packages.add("com.android.launcher3")
        packages.add("com.sec.android.app.launcher")
        packages.add("com.huawei.android.launcher")
        packages.add("com.oppo.launcher")
        packages.add("com.miui.securitycenter")
        packages.add("com.miui.home")
        return packages
    }

    private fun showOverlay(targetPackage: String) {
        if (isOverlayAdded && currentBlockedPackageName == targetPackage) {
            return
        }
        
        currentBlockedPackageName = targetPackage
        
        if (isOverlayAdded) {
            try {
                windowManager?.removeView(overlayLayout)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            isOverlayAdded = false
        }
        
        overlayLayout = createOverlayView(targetPackage)
        
        val layoutParams = WindowManager.LayoutParams().apply {
            type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            format = PixelFormat.TRANSLUCENT
            flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_FULLSCREEN or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
            gravity = Gravity.CENTER
        }
        
        try {
            windowManager?.addView(overlayLayout, layoutParams)
            isOverlayAdded = true
        } catch (e: Exception) {
            e.printStackTrace()
            isOverlayAdded = false
        }
    }

    private fun hideOverlay() {
        if (isOverlayAdded && overlayLayout != null) {
            try {
                windowManager?.removeView(overlayLayout)
            } catch (e: Exception) {
                e.printStackTrace()
            }
            overlayLayout = null
            isOverlayAdded = false
            currentBlockedPackageName = null
        }
    }

    private fun createOverlayView(packageName: String): View {
        val density = resources.displayMetrics.density
        val dpToPx = { dp: Int -> (dp * density).toInt() }

        val parentLayout = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#EE0B0F19"))
        }

        val cardLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dpToPx(24), dpToPx(32), dpToPx(24), dpToPx(32))
            
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#161B22"))
                cornerRadius = dpToPx(20).toFloat()
                setStroke(dpToPx(2), Color.parseColor("#F85149"))
            }
            
            val params = FrameLayout.LayoutParams(
                dpToPx(320),
                FrameLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER
            }
            layoutParams = params
        }

        val iconView = TextView(this).apply {
            text = "🔒"
            textSize = 38f
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dpToPx(12))
        }
        cardLayout.addView(iconView)

        val titleView = TextView(this).apply {
            text = "Addiction Lock Activated"
            textSize = 18f
            setTextColor(Color.WHITE)
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dpToPx(4))
        }
        cardLayout.addView(titleView)

        val pm = packageManager
        val appLabel = try {
            val appInfo = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(appInfo).toString()
        } catch (e: Exception) {
            packageName.substringAfterLast(".")
        }

        val subtitleView = TextView(this).apply {
            text = "Access to $appLabel is restricted under your healthy screen time goals."
            textSize = 12f
            setTextColor(Color.parseColor("#8B949E"))
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dpToPx(16))
        }
        cardLayout.addView(subtitleView)

        val promptView = TextView(this).apply {
            text = "ENTER 6-DIGIT SHIELD PASSCODE:"
            textSize = 10f
            setTextColor(Color.parseColor("#58A6FF"))
            typeface = android.graphics.Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, dpToPx(8))
        }
        cardLayout.addView(promptView)

        val passwordEdit = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_VARIATION_PASSWORD
            hint = "••••••"
            setHintTextColor(Color.parseColor("#484F58"))
            setTextColor(Color.WHITE)
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(dpToPx(12), dpToPx(10), dpToPx(12), dpToPx(10))
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#0D1117"))
                cornerRadius = dpToPx(10).toFloat()
                setStroke(dpToPx(1), Color.parseColor("#30363D"))
            }
            
            val editParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 0, 0, dpToPx(8))
            }
            layoutParams = editParams
        }
        cardLayout.addView(passwordEdit)

        val errorView = TextView(this).apply {
            text = ""
            textSize = 11f
            setTextColor(Color.parseColor("#F85149"))
            gravity = Gravity.CENTER
            visibility = View.GONE
            setPadding(0, 0, 0, dpToPx(12))
        }
        cardLayout.addView(errorView)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            weightSum = 2f
        }

        val closeBtn = Button(this).apply {
            text = "EXIT APP"
            textSize = 11f
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#21262D"))
                cornerRadius = dpToPx(8).toFloat()
            }
            val btnParams = LinearLayout.LayoutParams(
                0,
                dpToPx(40),
                0.9f
            ).apply {
                setMargins(0, 0, dpToPx(8), 0)
            }
            layoutParams = btnParams
            
            setOnClickListener {
                val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                startActivity(homeIntent)
            }
        }
        btnRow.addView(closeBtn)

        val bypassBtn = Button(this).apply {
            text = "BYPASS"
            textSize = 11f
            setTextColor(Color.WHITE)
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.parseColor("#F85149"))
                cornerRadius = dpToPx(8).toFloat()
            }
            val btnParams = LinearLayout.LayoutParams(
                0,
                dpToPx(40),
                1.1f
            )
            layoutParams = btnParams
            
            setOnClickListener {
                val entered = passwordEdit.text.toString()
                scope.launch(Dispatchers.IO) {
                    val database = AppDatabase.getDatabase(this@OverlayBlockerService)
                    val settings = database.settingsDao().getSettings()
                    
                    withContext(Dispatchers.Main) {
                        if (settings != null && entered == settings.addictionPassword) {
                            errorView.visibility = View.GONE
                            scope.launch(Dispatchers.IO) {
                                database.settingsDao().insertSettings(settings.copy(addictionEnabled = false))
                                withContext(Dispatchers.Main) {
                                    hideOverlay()
                                    Toast.makeText(this@OverlayBlockerService, "Bypass granted. Addiction Shield paused.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        } else {
                            errorView.text = "Incorrect shield passcode!"
                            errorView.visibility = View.VISIBLE
                        }
                    }
                }
            }
        }
        btnRow.addView(bypassBtn)

        cardLayout.addView(btnRow)
        parentLayout.addView(cardLayout)
        return parentLayout
    }

    override fun onDestroy() {
        checkRunning = false
        hideOverlay()
        job.cancel()
        super.onDestroy()
    }
}
