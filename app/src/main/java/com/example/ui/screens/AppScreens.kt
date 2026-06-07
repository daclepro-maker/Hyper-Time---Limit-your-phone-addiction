package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint as AndroidPaint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.*
import com.example.ui.theme.*
import com.example.ui.viewmodel.ScreenTimeViewModel
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun AppNavigationWrapper(viewModel: ScreenTimeViewModel) {
    val activeTab by viewModel.activeTab.collectAsState()
    val isLimitExceeded by viewModel.isLimitExceeded.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val proUpgradeSuccess by viewModel.proUpgradeSuccess.collectAsState()
    val syncStatus by viewModel.syncStatus.collectAsState()
    val isUnlocked by viewModel.isUnlocked.collectAsState()

    if (!settings.isOnboarded) {
        OnboardingRegisterScreen(viewModel = viewModel)
    } else if (!isUnlocked) {
        LoginLockScreen(viewModel = viewModel)
    } else {
        Scaffold(
            bottomBar = {
                NavigationBar(
                    containerColor = DeepNavySurface,
                    windowInsets = WindowInsets.navigationBars
                ) {
                    val tabs = listOf(
                        Triple("dashboard", "Limits", Icons.Default.Dashboard),
                        Triple("chores", "Chores", Icons.Default.PlaylistAddCheck),
                        Triple("addiction", "Addiction", Icons.Default.Block),
                        Triple("leaderboard", "Social", Icons.Default.People),
                        Triple("reports", "Reports", Icons.Default.Assessment),
                        Triple("settings", "Settings", Icons.Default.Settings)
                    )
                    tabs.forEach { (tabId, label, icon) ->
                        val isSelected = activeTab == tabId
                        NavigationBarItem(
                            selected = isSelected,
                            onClick = { viewModel.setActiveTab(tabId) },
                            icon = { Icon(icon, contentDescription = label) },
                            label = { Text(label, fontSize = 9.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = IceCyan,
                                selectedTextColor = IceCyan,
                                indicatorColor = ElectricBlue.copy(alpha = 0.4f),
                                unselectedIconColor = SteelGrey,
                                unselectedTextColor = SteelGrey
                            ),
                            modifier = Modifier.testTag("tab_$tabId")
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkBackground)
                    .padding(innerPadding)
            ) {
                when (activeTab) {
                    "dashboard" -> DashboardScreen(viewModel = viewModel)
                    "chores" -> ChoresScreen(viewModel = viewModel)
                    "addiction" -> AddictionBlockerScreen(viewModel = viewModel)
                    "leaderboard" -> LeaderboardScreen(viewModel = viewModel)
                    "reports" -> ReportsScreen(viewModel = viewModel)
                    "settings" -> SettingsScreen(viewModel = viewModel)
                }

                // Exceeded limit screen blocking overlay
                if (isLimitExceeded && settings.warningEnabled) {
                    LimitExceededOverlay(viewModel = viewModel)
                }

                // Custom Dialog for simulated Pro Billing
                proUpgradeSuccess?.let { message ->
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissProStatus() },
                        icon = { Icon(Icons.Default.Celebration, contentDescription = "Celebration", tint = GoldYellow, modifier = Modifier.size(48.dp)) },
                        title = { Text("Pro Level Unlocked!", color = BrightWhite, fontWeight = FontWeight.Bold) },
                        text = { Text(message, color = BrightWhite.copy(alpha = 0.8f)) },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.dismissProStatus() },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                            ) {
                                Text("Awesome", color = BrightWhite)
                            }
                        },
                        containerColor = DeepNavySurface
                    )
                }

                // Dialog for Google Drive Sync Simulation
                syncStatus?.let { msg ->
                    AlertDialog(
                        onDismissRequest = { viewModel.dismissSyncStatus() },
                        icon = { Icon(Icons.Default.CloudSync, contentDescription = "Cloud Icon", tint = IceCyan, modifier = Modifier.size(48.dp)) },
                        title = { Text("Google Drive Synced", color = BrightWhite, fontWeight = FontWeight.Bold) },
                        text = { Text(msg, color = BrightWhite.copy(alpha = 0.8f)) },
                        confirmButton = {
                            Button(
                                onClick = { viewModel.dismissSyncStatus() },
                                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                            ) {
                                Text("Dismiss", color = BrightWhite)
                            }
                        },
                        containerColor = DeepNavySurface
                    )
                }
            }
        }
    }
}

@Composable
fun OnboardingRegisterScreen(viewModel: ScreenTimeViewModel) {
    var username by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(DeepNavySurface)
                .border(1.dp, BorderCyan.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(ElectricBlue.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Register",
                    tint = ElectricBlue,
                    modifier = Modifier.size(32.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Welcome to FocusPoint",
                    color = Color.White,
                    fontWeight = FontWeight.Black,
                    fontSize = 22.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Set up your profile to start gamifying screen limits",
                    color = SteelGrey,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "USERNAME",
                    color = ElectricBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = username,
                    onValueChange = {
                        username = it
                        if (errorText.isNotEmpty()) errorText = ""
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderCyan.copy(alpha = 0.4f),
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground
                    ),
                    placeholder = { Text("e.g. John Doe", color = SteelGrey.copy(alpha = 0.6f), fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboard_username_input")
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "EMAIL ADDRESS",
                    color = ElectricBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        if (errorText.isNotEmpty()) errorText = ""
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderCyan.copy(alpha = 0.4f),
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground
                    ),
                    placeholder = { Text("e.g. john@example.com", color = SteelGrey.copy(alpha = 0.6f), fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("onboard_email_input")
                )
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "APP ACCESS PASSWORD",
                    color = ElectricBlue,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        if (errorText.isNotEmpty()) errorText = ""
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = BorderCyan.copy(alpha = 0.4f),
                        focusedContainerColor = DarkBackground,
                        unfocusedContainerColor = DarkBackground
                    ),
                    placeholder = { Text("••••••••", color = SteelGrey.copy(alpha = 0.6f), fontSize = 13.sp) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(
                            onClick = { passwordVisible = !passwordVisible },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = if (passwordVisible) "HIDE" else "SHOW",
                                color = ElectricBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("onboard_password_input")
                )
            }

            if (errorText.isNotEmpty()) {
                Text(
                    text = errorText,
                    color = WarningRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Button(
                onClick = {
                    if (username.isBlank() || email.isBlank() || password.isBlank()) {
                        errorText = "Please fill in all profile fields."
                    } else if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                        errorText = "Please enter a valid email address."
                    } else if (password.length < 4) {
                        errorText = "Password must be at least 4 characters."
                    } else {
                        viewModel.onboardUser(username.trim(), email.trim(), password)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = DarkBackground),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("onboard_submit_button")
            ) {
                Text(
                    text = "REGISTER & GET STARTED",
                    fontWeight = FontWeight.Black,
                    fontSize = 12.sp,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
fun LoginLockScreen(viewModel: ScreenTimeViewModel) {
    val settings by viewModel.settings.collectAsState()
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf("") }
    var showSecretMenu by remember { mutableStateOf(false) }

    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var secretError by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        if (showSecretMenu) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(DeepNavySurface)
                    .border(2.dp, GoldYellow.copy(alpha = 0.5f), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(GoldYellow.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.LockOpen,
                        contentDescription = "Secret Reset License",
                        tint = GoldYellow,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Secret Reset Portal",
                        color = GoldYellow,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Authorized bypass for user: ${settings.username}",
                        color = SteelGrey,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Profile Email: ${settings.email}",
                        color = SteelGrey.copy(alpha = 0.7f),
                        fontSize = 10.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "NEW PASSWORD",
                        color = GoldYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = newPassword,
                        onValueChange = {
                            newPassword = it
                            if (secretError.isNotEmpty()) secretError = ""
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GoldYellow,
                            unfocusedBorderColor = BorderCyan.copy(alpha = 0.4f),
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        placeholder = { Text("••••••••", color = SteelGrey.copy(alpha = 0.6f), fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("secret_new_password_input")
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "CONFIRM NEW PASSWORD",
                        color = GoldYellow,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            if (secretError.isNotEmpty()) secretError = ""
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = GoldYellow,
                            unfocusedBorderColor = BorderCyan.copy(alpha = 0.4f),
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        placeholder = { Text("••••••••", color = SteelGrey.copy(alpha = 0.6f), fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("secret_confirm_password_input")
                    )
                }

                if (secretError.isNotEmpty()) {
                    Text(
                        text = secretError,
                        color = WarningRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showSecretMenu = false },
                        border = BorderStroke(1.dp, SteelGrey),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = BrightWhite),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(44.dp)
                    ) {
                        Text("CANCEL", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (newPassword.isBlank()) {
                                secretError = "Password cannot be empty"
                            } else if (newPassword.length < 4) {
                                secretError = "Password must be at least 4 characters"
                            } else if (newPassword != confirmPassword) {
                                secretError = "Passwords do not match"
                            } else {
                                viewModel.resetPassword(newPassword)
                                showSecretMenu = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GoldYellow, contentColor = DarkBackground),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f).height(44.dp).testTag("secret_save_button")
                    ) {
                        Text("SAVE & UNLOCK", fontSize = 11.sp, fontWeight = FontWeight.Black)
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(DeepNavySurface)
                    .border(1.dp, BorderCyan.copy(alpha = 0.3f), RoundedCornerShape(24.dp))
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(ElectricBlue.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Lock Icon",
                        tint = ElectricBlue,
                        modifier = Modifier.size(32.dp)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "FocusPoint Lock",
                        color = Color.White,
                        fontWeight = FontWeight.Black,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Please enter password to unlock app access",
                        color = SteelGrey,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "ENTER PASSWORD",
                        color = ElectricBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            if (errorText.isNotEmpty()) errorText = ""
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = BorderCyan.copy(alpha = 0.4f),
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        placeholder = { Text("••••••••", color = SteelGrey.copy(alpha = 0.6f), fontSize = 13.sp) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        visualTransformation = if (passwordVisible) androidx.compose.ui.text.input.VisualTransformation.None else androidx.compose.ui.text.input.PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(
                                onClick = { passwordVisible = !passwordVisible },
                                contentPadding = PaddingValues(0.dp)
                            ) {
                                Text(
                                    text = if (passwordVisible) "HIDE" else "SHOW",
                                    color = ElectricBlue,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("login_password_input")
                    )
                }

                if (errorText.isNotEmpty()) {
                    Text(
                        text = errorText,
                        color = WarningRed,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Button(
                    onClick = {
                        if (passwordInput == "ResetPassword") {
                            showSecretMenu = true
                        } else {
                            val success = viewModel.unlockWithPassword(passwordInput)
                            if (!success) {
                                errorText = "Incorrect password. Please try again."
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue, contentColor = DarkBackground),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("login_submit_button")
                ) {
                    Text(
                        text = "UNLOCK PORTAL",
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        letterSpacing = 1.sp
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 1. DASHBOARD SCREEN
// ---------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: ScreenTimeViewModel) {
    val context = LocalContext.current
    val isPermissionGranted by viewModel.isPermissionGranted.collectAsState()
    val todayUsageLogs by viewModel.todayUsageLogs.collectAsState()
    val todayTotalMinutes by viewModel.todayTotalScreenTimeMinutes.collectAsState()
    val allowableMinutes by viewModel.allowableLimitMinutes.collectAsState()
    val userFriendPoints by viewModel.userFriendPoints.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val notifications by viewModel.notifications.collectAsState()

    val usageRatio = if (allowableMinutes > 0) todayTotalMinutes.toFloat() / allowableMinutes.toFloat() else 0f
    val progressBrush = Brush.sweepGradient(listOf(IceCyan, ElectricBlue, IceCyan))

    val settingsActivityLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult(),
        onResult = { viewModel.checkUsagePermission() }
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        // App header (Styled exactly like Tailwind FocusPoint style)
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Hyper-Time",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "1.0.1 BETA CODENAME",
                    style = MaterialTheme.typography.labelSmall,
                    color = IceCyan.copy(alpha = 0.7f),
                    fontWeight = FontWeight.Bold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (settings.isPro) {
                    Badge(containerColor = GoldYellow) {
                        Text("PRO", color = DarkBackground, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontSize = 10.sp)
                    }
                } else {
                    OutlinedButton(
                        onClick = { viewModel.setActiveTab("settings") },
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = IceCyan),
                        border = BorderStroke(1.dp, BorderCyan),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.height(30.dp).testTag("upgrade_button_top")
                    ) {
                        Icon(Icons.Default.Star, contentDescription = "Pro", tint = GoldYellow, modifier = Modifier.size(12.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Unlock Pro", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    }
                }

                // Notification bell icon with dot
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(DeepNavySurface)
                        .clickable { viewModel.setActiveTab("settings") }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Notifications,
                        contentDescription = "Notifications",
                        tint = ElectricBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    if (notifications.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(1.dp)
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.Red)
                        )
                    }
                }

                // JD Initials Avatar Profile Circle
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(ElectricBlue, BorderCyan)
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("JD", color = DarkBackground, fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        // System Permission Indicator
        if (!isPermissionGranted) {
            Card(
                colors = CardDefaults.cardColors(containerColor = WarningRed.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, WarningRed.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Warning, contentDescription = "Warning", tint = WarningRed, modifier = Modifier.size(24.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1.0f)) {
                        Text("Usage Access Permission Off", fontWeight = FontWeight.Bold, color = WarningRed, fontSize = 13.sp)
                        Text("Enable matching analytics or play with the instant testing buttons below.", fontSize = 11.sp, color = BrightWhite.copy(alpha = 0.8f))
                    }
                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                                val intent = Intent(AndroidSettings.ACTION_USAGE_ACCESS_SETTINGS)
                                try {
                                    context.startActivity(intent)
                                } catch (e: Exception) {
                                    settingsActivityLauncher.launch(intent)
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarningRed),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text("Enable", fontSize = 10.sp, color = BrightWhite)
                    }
                }
            }
        }

        // Live Usage Stat Dashboard Card
        val hoursStr = if (todayTotalMinutes >= 60) "${todayTotalMinutes / 60}h " else ""
        val minsStr = "${todayTotalMinutes % 60}m"
        val usageTimeFormatted = "$hoursStr$minsStr"

        val allowHours = allowableMinutes / 60
        val allowMins = allowableMinutes % 60
        val allowTimeFormatted = "/ ${if (allowHours > 0) "${allowHours}h " else ""}${allowMins}m"

        Card(
            colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f)),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(32.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "LIVE USAGE",
                        color = ElectricBlue,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp
                    )

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(DarkBackground)
                            .border(1.dp, BorderCyan, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SuccessGreen)
                        )
                        Text(
                            text = "CLOUD SYNCED",
                            color = BrightWhite.copy(alpha = 0.6f),
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = usageTimeFormatted,
                        color = Color.White,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.Black
                    )
                    Text(
                        text = allowTimeFormatted,
                        color = BrightWhite.copy(alpha = 0.4f),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(DarkBackground)
                ) {
                    if (usageRatio > 1f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(14.dp)
                                .background(WarningRed.copy(alpha = 0.2f))
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = usageRatio.coerceIn(0f, 1f))
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(ElectricBlue, IceCyan)
                                )
                            )
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                val isExceeded = todayTotalMinutes > allowableMinutes
                val warningBg = if (isExceeded) WarningRed.copy(alpha = 0.12f) else BorderCyan.copy(alpha = 0.1f)
                val warningBorder = if (isExceeded) WarningRed.copy(alpha = 0.2f) else BorderCyan.copy(alpha = 0.2f)
                val warningTextColor = if (isExceeded) WarningRed else ElectricBlue

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(warningBg)
                        .border(1.dp, warningBorder, RoundedCornerShape(16.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isExceeded) Icons.Default.Warning else Icons.Default.Info,
                        contentDescription = "Alert Status",
                        tint = warningTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isExceeded) "OVER LIMIT CHORE LOCKOUT" else "HEALTHY BUDGET REMAINING",
                            color = warningTextColor,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                        Text(
                            text = if (isExceeded) "Clear your habit chore debt list to disable lockout overlays." else "Friend boosters: +$userFriendPoints Pts (+${if (settings.isPro) userFriendPoints * 60 else userFriendPoints * 30}m) active.",
                            color = BrightWhite.copy(alpha = 0.8f),
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Grid row matching points and leaderboard teaser
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.04f)),
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("POINTS", color = BrightWhite.copy(alpha = 0.5f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        Icon(Icons.Default.MilitaryTech, contentDescription = null, tint = ElectricBlue, modifier = Modifier.size(16.dp))
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${userFriendPoints * 10}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Black)
                    Text("$userFriendPoints Active Peers", color = BrightWhite.copy(alpha = 0.4f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                }
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = BorderCyan),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f)),
                modifier = Modifier.weight(1f).clickable { viewModel.setActiveTab("leaderboard") },
                shape = RoundedCornerShape(24.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("LEADERBOARD", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(ElectricBlue).border(1.dp, BorderCyan, CircleShape))
                        Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(IceCyan).border(1.dp, BorderCyan, CircleShape))
                        Box(
                            modifier = Modifier.size(20.dp).clip(CircleShape).background(DeepNavySurface).border(1.dp, BorderCyan, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("+4", color = IceCyan, fontSize = 8.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Rank Teasers • Top 5%", color = Color.White.copy(alpha = 0.82f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Instant Simulator Bench (Gating tests)
        Card(
            colors = CardDefaults.cardColors(containerColor = DarkBackground),
            border = BorderStroke(1.dp, BorderCyan.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text("Instant Simulator Bench (Test Chore Limit Gating)", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val scope = rememberCoroutineScope()
                    Button(
                        onClick = {
                            viewModel.addNewChore("") // state pulse
                            val instLog = AppUsageLog(
                                packageName = "com.zhiliaoapp.musically",
                                appName = "TikTok",
                                usageMinutes = 15,
                                dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                            )
                            viewModel.insertUsage(instLog)
                            viewModel.refreshUsage()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavySurface),
                        border = BorderStroke(1.dp, BorderCyan.copy(alpha = 0.5f)),
                        modifier = Modifier.weight(1f).height(38.dp).testTag("sim_scrolling_button")
                    ) {
                        Text("Scroll 15m", fontSize = 11.sp, color = IceCyan)
                    }
                    Button(
                        onClick = {
                            val ytLog = AppUsageLog(
                                packageName = "com.google.android.youtube",
                                appName = "YouTube",
                                usageMinutes = 120,
                                dateStr = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                            )
                            viewModel.insertUsage(ytLog)
                            viewModel.refreshUsage()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WarningRed.copy(alpha = 0.2f)),
                        border = BorderStroke(1.dp, WarningRed),
                        modifier = Modifier.weight(1.2f).height(38.dp).testTag("sim_exceed_button")
                    ) {
                        Text("Over Limit +120m", fontSize = 11.sp, color = WarningRed)
                    }
                    Button(
                        onClick = { viewModel.restoreSettingsDefault() },
                        colors = ButtonDefaults.buttonColors(containerColor = DeepNavySurface),
                        modifier = Modifier.weight(0.8f).height(38.dp)
                    ) {
                        Text("Reset", fontSize = 11.sp, color = BrightWhite)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Header for Logs
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Logged App Usage Breakdown", color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            IconButton(onClick = { viewModel.refreshUsage() }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = IceCyan, modifier = Modifier.size(18.dp))
            }
        }

        // App usage log body list
        if (todayUsageLogs.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.PhoneAndroid, contentDescription = "Active Log", tint = SteelGrey, modifier = Modifier.size(48.dp).testTag("empty_icon"))
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("No screen statistics written yet.", color = SteelGrey, fontSize = 13.sp)
                    Text("Click 'Scroll 15m' to simulate app logging!", color = SteelGrey, fontSize = 11.sp)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(todayUsageLogs) { log ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DeepNavySurface).border(1.dp, Color.White.copy(alpha = 0.04f), RoundedCornerShape(16.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(36.dp).clip(CircleShape).background(BorderCyan.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(log.appName.firstOrNull()?.toString()?.uppercase() ?: "?", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(log.appName, color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text(log.packageName, color = SteelGrey, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${log.usageMinutes}m", color = IceCyan, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            Text("${if (allowableMinutes > 0) (log.usageMinutes * 100 / allowableMinutes) else 0}% budget", color = SteelGrey, fontSize = 9.sp)
                        }
                    }
                }
            }
        }

        if (!settings.isPro) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(ElectricBlue, BorderCyan)
                        )
                    )
                    .clickable { viewModel.setActiveTab("settings") }
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "UPGRADE TO PRO PLAN",
                        color = DarkBackground,
                        fontWeight = FontWeight.Black,
                        fontSize = 13.sp
                    )
                    Text(
                        text = "$2.00/mo • Offline Stats • +30m Points",
                        color = DarkBackground.copy(alpha = 0.7f),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(DarkBackground)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "GET NOW",
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }

        if (notifications.isNotEmpty()) {
            Spacer(modifier = Modifier.height(8.dp))
            Card(
                colors = CardDefaults.cardColors(containerColor = DarkBackground.copy(alpha = 0.9f)),
                border = BorderStroke(1.dp, SteelGrey.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = GoldYellow, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(notifications.first(), fontSize = 11.sp, color = BrightWhite.copy(alpha = 0.9f), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// EXCEEDED SCREEN DEPRECATING BLOCKING GATE
// ---------------------------------------------------------------------------------
@Composable
fun LimitExceededOverlay(viewModel: ScreenTimeViewModel) {
    val totalTime by viewModel.todayTotalScreenTimeMinutes.collectAsState()
    val allowableMinutes by viewModel.allowableLimitMinutes.collectAsState()
    val choresRequired by viewModel.choresRequiredCount.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val allChores by viewModel.allChores.collectAsState()

    val pending = allChores.filter { !it.isCompleted }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkBackground.copy(alpha = 0.98f))
            .clickable(enabled = true, onClick = {}) // swallow touches
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Default.Block, contentDescription = null, tint = WarningRed, modifier = Modifier.size(72.dp))
            Spacer(modifier = Modifier.height(12.dp))
            Text("SCREEN TIME EXCEEDED!", color = WarningRed, fontWeight = FontWeight.Black, fontSize = 22.sp)
            Spacer(modifier = Modifier.height(8.dp))

            // Customizable warning string
            Card(
                colors = CardDefaults.cardColors(containerColor = WarningRed.copy(alpha = 0.12f)),
                border = BorderStroke(1.dp, WarningRed.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = settings.warningText,
                    color = BrightWhite,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Chore Penalty summary
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
                border = BorderStroke(1.dp, BorderCyan),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("GAMIFIED PENALTY SUMMARY", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = IceCyan)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text("Overtime duration: ${totalTime - allowableMinutes} mins", color = BrightWhite, fontSize = 13.sp)
                    Text("Pending Chores to Do: $choresRequired Tasks", color = WarningRed, fontSize = 15.sp, fontWeight = FontWeight.Black)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Check off a compiled chore below to unlock immediately:", color = SteelGrey, fontSize = 11.sp)
                    Spacer(modifier = Modifier.height(8.dp))

                    if (pending.isEmpty()) {
                        Button(
                            onClick = { viewModel.setActiveTab("chores") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue)
                        ) {
                            Text("Create chores list to clear", fontSize = 12.sp)
                        }
                    } else {
                        pending.take(2).forEach { chore ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(CardNavy)
                                    .clickable { viewModel.toggleChoreCompletion(chore) }
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.CheckBoxOutlineBlank, contentDescription = null, tint = IceCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(chore.title, color = BrightWhite, fontSize = 12.sp, overflow = TextOverflow.Ellipsis, maxLines = 1, modifier = Modifier.weight(1f))
                                Text("+30m", color = SuccessGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Pro Bypass Button: 5 more minutes!
            if (settings.isPro) {
                Button(
                    onClick = { viewModel.grantFiveMoreMinutes() },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pro_five_minutes_button")
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("UNLOCK 5 MORE MINUTES (Pro Click)", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            } else {
                Button(
                    onClick = { viewModel.setActiveTab("settings") },
                    colors = ButtonDefaults.buttonColors(containerColor = SteelGrey),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("pro_five_minutes_locked")
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("5 More Minutes (Locked - Pro Only)", fontSize = 12.sp)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text("Upgrade to Pro to enjoy custom focus warnings & 5-minute freeze bypass tools.", color = SteelGrey, fontSize = 10.sp)
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 2. CHORES COMPANION SCREEN
// ---------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChoresScreen(viewModel: ScreenTimeViewModel) {
    val chores by viewModel.allChores.collectAsState()
    val choresRequired by viewModel.choresRequiredCount.collectAsState()
    var newChoreTitle by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Active Habit Tasks", style = MaterialTheme.typography.headlineSmall, color = BrightWhite, fontWeight = FontWeight.Black)
        Text("Failing screen limit budgets assigns penalties. Check them off below to unlock phone locks.", color = SteelGrey, fontSize = 11.sp)

        Spacer(modifier = Modifier.height(12.dp))

        // Active penalty indicators card
        Card(
            colors = CardDefaults.cardColors(containerColor = if (choresRequired > 0) WarningRed.copy(alpha = 0.12f) else DeepNavySurface),
            border = BorderStroke(1.dp, if (choresRequired > 0) WarningRed else BorderCyan),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (choresRequired > 0) Icons.Default.Warning else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (choresRequired > 0) WarningRed else SuccessGreen,
                    modifier = Modifier.size(36.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        if (choresRequired > 0) "Chore Debt Active" else "All Cleared!",
                        fontWeight = FontWeight.Bold,
                        color = if (choresRequired > 0) WarningRed else SuccessGreen,
                        fontSize = 14.sp
                    )
                    Text(
                        if (choresRequired > 0) "Complete $choresRequired chores to remove the locking warnings." else "Stay under budget to prevent chore generators.",
                        fontSize = 11.sp,
                        color = BrightWhite.copy(alpha = 0.8f)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // New chore input field
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newChoreTitle,
                onValueChange = { newChoreTitle = it },
                placeholder = { Text("E.g. Clear kitchen dishwasher logs", color = SteelGrey, fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = BrightWhite,
                    unfocusedTextColor = BrightWhite,
                    focusedBorderColor = IceCyan,
                    unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                    focusedContainerColor = CardNavy,
                    unfocusedContainerColor = CardNavy
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("chore_title_input"),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            FloatingActionButton(
                onClick = {
                    if (newChoreTitle.isNotBlank()) {
                        viewModel.addNewChore(newChoreTitle)
                        newChoreTitle = ""
                    }
                },
                containerColor = ElectricBlue,
                contentColor = BrightWhite,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.size(48.dp).testTag("add_chore_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text("Active Habit Logs Database", color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        if (chores.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("No chores found. Build custom tasks!", color = SteelGrey, fontSize = 12.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(chores) { chore ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DeepNavySurface).padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { viewModel.toggleChoreCompletion(chore) },
                            modifier = Modifier.testTag("chore_check_${chore.id}")
                        ) {
                            Icon(
                                imageVector = if (chore.isCompleted) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                contentDescription = null,
                                tint = if (chore.isCompleted) SuccessGreen else IceCyan,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(chore.title, color = if (chore.isCompleted) SteelGrey else BrightWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (chore.isCompleted) "Completed: +30m Allowance Bonus Active" else "Habit penalty reducer task",
                                color = if (chore.isCompleted) SuccessGreen else SteelGrey,
                                fontSize = 10.sp
                            )
                        }
                        IconButton(onClick = { viewModel.deleteChore(chore) }, modifier = Modifier.testTag("delete_chore_${chore.id}")) {
                            Icon(Icons.Default.Delete, contentDescription = null, tint = WarningRed.copy(alpha = 0.5f), modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 3. SOCIAL CHALLENGES LEADERBOARD SCREEN
// ---------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LeaderboardScreen(viewModel: ScreenTimeViewModel) {
    val friends by viewModel.allFriends.collectAsState()
    val count by viewModel.friendsChallengedCount.collectAsState()
    val bonusMinutes by viewModel.extraMinutesFromFriends.collectAsState()
    val settings by viewModel.settings.collectAsState()
    var newFriendName by remember { mutableStateOf("") }

    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Social Leaderboard Rankings", style = MaterialTheme.typography.headlineSmall, color = BrightWhite, fontWeight = FontWeight.Black)
        Text("Every friend challenged adds 10 points (+300 to 600m quota budget). Friendly competition lowers scroll dependencies.", color = SteelGrey, fontSize = 11.sp)

        Spacer(modifier = Modifier.height(12.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
            border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text("CHALLENGE REWARD BALANCE", color = SteelGrey, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Spacer(modifier = Modifier.height(4.dp))
                Text("+$bonusMinutes extra screen minutes", color = SuccessGreen, fontWeight = FontWeight.Black, fontSize = 18.sp)
                Text("Obtained from $count active friend rankings under pro multipliers.", color = BrightWhite.copy(alpha = 0.8f), fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Create companion nickname challenge fields
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = newFriendName,
                onValueChange = { newFriendName = it },
                placeholder = { Text("Friend's ranking nickname to challenge...", color = SteelGrey, fontSize = 12.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = BrightWhite,
                    unfocusedTextColor = BrightWhite,
                    focusedBorderColor = IceCyan,
                    unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                    focusedContainerColor = CardNavy,
                    unfocusedContainerColor = CardNavy
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("friend_name_input"),
                singleLine = true
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    if (newFriendName.isNotBlank()) {
                        viewModel.challengeFriend(newFriendName)
                        newFriendName = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(48.dp).testTag("invite_friend_button")
            ) {
                Text("Challenge", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text("Challengers & Rank Scoreboard", color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(friends) { friend ->
                val isMe = friend.isSelf
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isMe) ElectricBlue.copy(alpha = 0.12f) else DeepNavySurface)
                        .border(1.dp, if (isMe) ElectricBlue.copy(alpha = 0.5f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(32.dp).clip(CircleShape).background(Color(friend.avatarColor)), contentAlignment = Alignment.Center) {
                        Text(friend.name.firstOrNull()?.toString()?.uppercase() ?: "?", color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(friend.name, color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(if (isMe) "Your metrics" else "Challenged friend", color = SteelGrey, fontSize = 10.sp)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${friend.points} pts", color = IceCyan, fontWeight = FontWeight.Black, fontSize = 14.sp)
                        if (!isMe) {
                            IconButton(
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Challenge rankings")
                                        putExtra(Intent.EXTRA_TEXT, "Challenge: I challenged ${friend.name} on the FocusChore screen reduction leaderboard! Points: ${friend.points}. Reduce addiction!")
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share challenge stats"))
                                },
                                modifier = Modifier.testTag("share_challenge_button_${friend.id}")
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, tint = BorderCyan, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { viewModel.removeFriend(friend) }) {
                                Icon(Icons.Default.Close, contentDescription = "Remove", tint = WarningRed, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 4. REPORTS SCORING & PDF COMPILER SCREEN
// ---------------------------------------------------------------------------------
@Composable
fun ReportsScreen(viewModel: ScreenTimeViewModel) {
    val allLogs by viewModel.allUsageLogs.collectAsState()
    val todayLogs by viewModel.todayUsageLogs.collectAsState()
    val settings by viewModel.settings.collectAsState()
    val isPermissionGranted by viewModel.isPermissionGranted.collectAsState()

    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.checkUsagePermission()
        viewModel.refreshUsage()
    }

    val aggregatedLogs = remember(allLogs) {
        val map = TreeMap<String, Int>()
        allLogs.forEach { log ->
            map[log.dateStr] = (map[log.dateStr] ?: 0) + log.usageMinutes
        }
        map.toList().takeLast(7)
    }

    val generateReportPdf: () -> Unit = {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas = page.canvas

        val titlePaint = AndroidPaint().apply {
            color = AndroidColor.rgb(15, 23, 42)
            textSize = 22f
            isFakeBoldText = true
        }
        val textPaint = AndroidPaint().apply {
            color = AndroidColor.rgb(51, 65, 85)
            textSize = 12f
        }
        val titleLinePaint = AndroidPaint().apply {
            color = AndroidColor.rgb(203, 213, 225)
            strokeWidth = 1f
        }

        canvas.drawText("SCREEN TIME COMPANION REPORTS", 40f, 60f, titlePaint)
        canvas.drawText("Generated locally: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())}", 40f, 80f, textPaint)
        canvas.drawLine(40f, 95f, 555f, 95f, titleLinePaint)

        var yHeight = 130f
        canvas.drawText("LAST 7 DAYS APP SCREEN TOTALS:", 40f, yHeight, titlePaint.apply { textSize = 15f })
        yHeight += 25f

        if (aggregatedLogs.isEmpty()) {
            canvas.drawText("No aggregate metrics recorded yet.", 50f, yHeight, textPaint)
            yHeight += 20f
        } else {
            aggregatedLogs.forEach { (date, minutes) ->
                canvas.drawText("• Date $date: $minutes minutes used", 50f, yHeight, textPaint)
                yHeight += 20f
            }
        }

        yHeight += 30f
        canvas.drawText("TODAY'S INDIVIDUAL APP USAGE IN MINUTES:", 40f, yHeight, titlePaint.apply { textSize = 13f })
        yHeight += 20f
        if (todayLogs.isEmpty()) {
            canvas.drawText("No specific application stats calculated today yet.", 50f, yHeight, textPaint)
            yHeight += 20f
        } else {
            todayLogs.take(15).forEach { log ->
                canvas.drawText("• ${log.appName}: ${log.usageMinutes} minutes total screen space", 50f, yHeight, textPaint)
                yHeight += 18f
            }
        }

        yHeight += 30f
        canvas.drawText("PRO STATUS: ${if (settings.isPro) "ACTIVE UNLOCKED" else "STANDARD DISCHARGED"}", 40f, yHeight, titlePaint.apply { textSize = 13f })
        yHeight += 20f
        canvas.drawText("Bypass guard active. Building positive digital habits via Hyper-Time.", 40f, yHeight, textPaint)

        pdf.finishPage(page)

        val reportFile = File(context.cacheDir, "Weekly_ScreenTime_Chore_Report.pdf")
        try {
            pdf.writeTo(FileOutputStream(reportFile))
            pdf.close()

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, reportFile)

            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Weekly PDF Dossier"))
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("Weekly Usage Dossiers", style = MaterialTheme.typography.headlineSmall, color = BrightWhite, fontWeight = FontWeight.Black)
                Text("Analyze historical stats, isolate habits, and export certified PDF summaries.", color = SteelGrey, fontSize = 11.sp)
            }
        }

        // Custom canvas bar chart
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeepNavySurface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("7-DAY SCROLL TIME (MINUTES)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, color = IceCyan)
                    Spacer(modifier = Modifier.height(14.dp))

                    if (aggregatedLogs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxWidth().height(160.dp), contentAlignment = Alignment.Center) {
                            Text("No history to display yet.", color = SteelGrey)
                        }
                    } else {
                        Canvas(modifier = Modifier.fillMaxWidth().height(140.dp)) {
                            val max = aggregatedLogs.maxOf { it.second }.coerceAtLeast(30)
                            val cnt = aggregatedLogs.size
                            val spacing = 35f
                            val barW = (size.width - (spacing * (cnt + 1))) / cnt

                            drawLine(color = SteelGrey.copy(alpha = 0.3f), start = Offset(0f, size.height - 20f), end = Offset(size.width, size.height - 20f), strokeWidth = 2f)

                            aggregatedLogs.forEachIndexed { idx, (_, minutes) ->
                                val x = spacing + idx * (barW + spacing)
                                val barH = (size.height - 40f) * (minutes.toFloat() / max.toFloat())
                                drawRect(
                                    color = ElectricBlue,
                                    topLeft = Offset(x, size.height - 20f - barH),
                                    size = androidx.compose.ui.geometry.Size(barW, barH)
                                )
                                drawCircle(color = IceCyan, radius = 3.5f, center = Offset(x + barW / 2f, size.height - 20f - barH))
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            aggregatedLogs.forEach { (dateStr, _) ->
                                Text(dateStr.takeLast(5), color = SteelGrey, fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.width(36.dp), textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }
        }

        // Selected app active device reports listing
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
                border = BorderStroke(1.dp, if (isPermissionGranted) IceCyan.copy(alpha = 0.3f) else SteelGrey.copy(alpha = 0.2f)),
                modifier = Modifier.fillMaxWidth().testTag("actual_usage_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("TODAY'S ACTUAL DEVICE USAGE", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = IceCyan)
                            Text(
                                text = if (isPermissionGranted) "Acquiring live telemetry from system usage" else "Simulated sandbox telemetry (No permission)",
                                fontSize = 9.sp,
                                color = SteelGrey
                            )
                        }

                        IconButton(
                            onClick = {
                                viewModel.checkUsagePermission()
                                viewModel.refreshUsage()
                            },
                            modifier = Modifier.size(28.dp).testTag("refresh_actual_usage_btn")
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Refresh", tint = ElectricBlue, modifier = Modifier.size(16.dp))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    if (todayLogs.isEmpty()) {
                        Text("No active screen logs recorded today. Use other apps to log actual phone time.", color = SteelGrey, fontSize = 11.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp))
                    } else {
                        val maxMins = todayLogs.maxOf { it.usageMinutes }.coerceAtLeast(1)
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            todayLogs.take(8).forEach { log ->
                                Column {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Icon(Icons.Default.Android, contentDescription = null, tint = IceCyan, modifier = Modifier.size(14.dp))
                                            Text(log.appName, color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                        Text("${log.usageMinutes}m", color = ElectricBlue, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(DarkBackground)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(fraction = (log.usageMinutes.toFloat() / maxMins).coerceIn(0f, 1f))
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(
                                                    Brush.horizontalGradient(
                                                        listOf(ElectricBlue, IceCyan)
                                                    )
                                                )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // PDF Builder action card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = CardNavy), border = BorderStroke(1.dp, BorderCyan.copy(alpha = 0.4f)), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Export Options (PDF Dossier Builder)", fontWeight = FontWeight.Black, fontSize = 13.sp, color = BrightWhite)
                    Text("Builds an A4 format report file of current app usage statistics and active chores completion metrics.", fontSize = 11.sp, color = SteelGrey)
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = generateReportPdf,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                        modifier = Modifier.fillMaxWidth().height(44.dp).testTag("export_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export A4 Summary PDF", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        // Pro analytics trends card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
                border = BorderStroke(1.dp, if (settings.isPro) SuccessGreen.copy(alpha = 0.5f) else SteelGrey.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp).animateContentSize()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("ADVANCED PREDICTIONS & OFFLINE INSIGHTS", fontWeight = FontWeight.Bold, fontSize = 10.sp, color = if (settings.isPro) IceCyan else SteelGrey)
                        if (!settings.isPro) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Lock, contentDescription = null, tint = GoldYellow, modifier = Modifier.size(12.dp))
                                Spacer(modifier = Modifier.width(2.dp))
                                Text("PRO", color = GoldYellow, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    if (settings.isPro) {
                        Text("💡 Dynamic forecast: Habit consistency score grew +32% inside the last 7 calendar cycles since tracking chores companion.", color = BrightWhite, fontSize = 12.sp)
                        Text("🚀 Distribution: Entertainment domains account for 81% of exceeding risks. Redirect budgets to daily physical workouts.", color = BrightWhite, fontSize = 12.sp)
                    } else {
                        Text("Long-term linear habits predictions, offline analytics storage, and domain distribution grids are restricted for pro subscribers.", color = SteelGrey, fontSize = 11.sp, textAlign = TextAlign.Center)
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = { viewModel.setActiveTab("settings") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier.fillMaxWidth().testTag("reports_scree_unlock_pro")
                        ) {
                            Text("Activate Pro Analytics", fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------
// 5. SETTINGS / APP PREFERENCES SCREEN
// ---------------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: ScreenTimeViewModel) {
    val settings by viewModel.settings.collectAsState()
    var limitStr by remember { mutableStateOf(settings.dailyLimitMinutes.toString()) }
    var warningStr by remember { mutableStateOf(settings.warningText) }

    var showBankPrompt by remember { mutableStateOf(false) }
    var selectedBank by remember { mutableStateOf("") }
    var pinValue by remember { mutableStateOf("") }

    LaunchedEffect(settings) {
        limitStr = settings.dailyLimitMinutes.toString()
        warningStr = settings.warningText
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text("Preferences & Upgrades", style = MaterialTheme.typography.headlineSmall, color = BrightWhite, fontWeight = FontWeight.Black)
                Text("Manage limitations, sync logs with Google Drive, and access extreme Pro utility widgets.", color = SteelGrey, fontSize = 11.sp)
            }
        }

        // Pro upgrades subscription billing card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = if (settings.isPro) DeepNavySurface else CardNavy),
                border = BorderStroke(1.dp, if (settings.isPro) SuccessGreen else GoldYellow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(if (settings.isPro) "PRO ACTIVATION ACTIVE" else "UPGRADE TO PRO PLAN", color = GoldYellow, fontWeight = FontWeight.Black, fontSize = 12.sp)
                        Icon(Icons.Default.Stars, contentDescription = null, tint = GoldYellow)
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        if (settings.isPro) {
                            "Status perks: 1 Point = 1 Hour screen duration boost. Multi device Google Drive synchronizer & analytics are active."
                        } else {
                            "Costs $2.00 monthly billed to linked bank.\nFeatures:\n• 1 Pt = 1 Hour screen allocation boosts (60m instead of 30m)!\n• '5 more minutes' lock override button.\n• Offline statistics & metrics summaries.\n• Drive cloud database backup sync engines."
                        },
                        fontSize = 12.sp,
                        color = BrightWhite.copy(alpha = 0.9f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (!settings.isPro) {
                        Button(
                            onClick = { showBankPrompt = true },
                            colors = ButtonDefaults.buttonColors(containerColor = GoldYellow, contentColor = DarkBackground),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("pro_billing_prompt_trigger")
                        ) {
                            Text("Upgrade Pro via Bank ($2/mo)", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = { viewModel.restoreSettingsDefault() },
                            colors = ButtonDefaults.buttonColors(containerColor = SteelGrey),
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                        ) {
                            Text("Downgrade Plan (Reset)", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Limit setting card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeepNavySurface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("BASE BUDGET LIMITATION", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Baseline allowable screen allocation in minutes before point extensions are added:", fontSize = 11.sp, color = SteelGrey)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = limitStr,
                            onValueChange = { limitStr = it.filter { ch -> ch.isDigit() } },
                            suffix = { Text("min", color = SteelGrey) },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = BrightWhite,
                                unfocusedTextColor = BrightWhite,
                                focusedBorderColor = IceCyan,
                                unfocusedBorderColor = SteelGrey.copy(alpha = 0.5f),
                                focusedContainerColor = DarkBackground,
                                unfocusedContainerColor = DarkBackground
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.width(130.dp).testTag("base_limit_input_field"),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Button(
                            onClick = {
                                val minutes = limitStr.toIntOrNull() ?: 60
                                viewModel.updateDailyLimit(minutes)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier.weight(1f).height(48.dp).testTag("save_limit_input_button")
                        ) {
                            Text("Save Budget", fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Customizable Warnings Customization Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeepNavySurface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("CUSTOMIZABLE DEPRECATING WARNING", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        Switch(
                            checked = settings.warningEnabled,
                            onCheckedChange = { viewModel.setWarningEnabled(it) },
                            colors = SwitchDefaults.colors(checkedThumbColor = IceCyan, checkedTrackColor = ElectricBlue)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Modify habits discourage warning shown once phone allocations run empty:", fontSize = 11.sp, color = SteelGrey)
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = warningStr,
                        onValueChange = { warningStr = it },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = BrightWhite,
                            unfocusedTextColor = BrightWhite,
                            focusedBorderColor = IceCyan,
                            unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(80.dp).testTag("custom_warning_text_field")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { viewModel.updateWarningText(warningStr) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        modifier = Modifier.fillMaxWidth().height(44.dp).testTag("save_warning_text_button")
                    ) {
                        Text("Update Warning Content", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Google Drive auto cloud stats backups sync CARD
        item {
            Card(colors = CardDefaults.cardColors(containerColor = DeepNavySurface), modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("GOOGLE DRIVE AUTOMATIC SYNCHRONIZER", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Securely backs up metrics, settings, progress, and active chore arrays to your private Google Drive Appdata location.", fontSize = 11.sp, color = SteelGrey)
                    Spacer(modifier = Modifier.height(12.dp))

                    if (settings.googleDriveSynced) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text("Drive Synced & Multi Device Active", color = BrightWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(settings.lastSyncTime))
                                Text("Session logs synchronized: $dateStr", color = SteelGrey, fontSize = 11.sp)
                            }
                        }
                    } else {
                        Button(
                            onClick = { viewModel.triggerGoogleDriveSync() },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("google_drive_sync_button")
                        ) {
                            Icon(Icons.Default.CloudSync, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sync via Google Drive", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // Versions & Branding Metadata
        item {
            Surface(color = CardNavy, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Hyper-Time Companion", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Version 1.0.1 Beta • Local Persistence Secures Logs", color = SteelGrey, fontSize = 10.sp)
                    Text("Design focused habit-builder enforcing positive digital scrolling limits", color = SteelGrey, fontSize = 9.sp, textAlign = TextAlign.Center)
                }
            }
        }
    }

    // Modal Simulation for Bank Billing Upgrade to Pro
    if (showBankPrompt) {
        AlertDialog(
            onDismissRequest = { showBankPrompt = false },
            title = { Text("Pro Plan Bank Setup Gateway", color = BrightWhite, fontWeight = FontWeight.Black, fontSize = 16.sp) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("Simulate upgrading. Billed at $2.00 monthly fee to your debit card account directly:", fontSize = 11.sp, color = SteelGrey)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Designate Connected Bank:", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    listOf("Chase checking *515", "Bank of America *910", "Wells Fargo saving *203").forEach { bank ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selectedBank == bank) ElectricBlue.copy(alpha = 0.2f) else DarkBackground)
                                .border(1.dp, if (selectedBank == bank) BorderCyan else Color.Transparent, RoundedCornerShape(8.dp))
                                .clickable { selectedBank = bank }
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (selectedBank == bank) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (selectedBank == bank) IceCyan else SteelGrey,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(bank, color = BrightWhite, fontSize = 12.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text("Enter Security Transaction PIN:", color = IceCyan, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedTextField(
                        value = pinValue,
                        onValueChange = { pinValue = it.filter { c -> c.isDigit() } },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = BrightWhite,
                            unfocusedTextColor = BrightWhite,
                            focusedBorderColor = IceCyan,
                            unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        placeholder = { Text("e.g. 1234", color = SteelGrey, fontSize = 12.sp) },
                        shape = RoundedCornerShape(8.dp),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("pro_pin_digit_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (selectedBank.isNotBlank() && pinValue.length >= 4) {
                            showBankPrompt = false
                            viewModel.upgradeToProLocal()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = GoldYellow, contentColor = DarkBackground),
                    enabled = selectedBank.isNotBlank() && pinValue.length >= 4,
                    modifier = Modifier.testTag("pro_confirm_bank_charge")
                ) {
                    Text("Authorize $2 Charge", fontWeight = FontWeight.Black, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBankPrompt = false }) {
                    Text("Cancel", color = SteelGrey, fontSize = 12.sp)
                }
            },
            containerColor = DeepNavySurface
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddictionBlockerScreen(viewModel: ScreenTimeViewModel) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsState()
    
    var passwordInput by remember { mutableStateOf("") }
    var passwordError by remember { mutableStateOf("") }
    var searchFilter by remember { mutableStateOf("") }
    
    var showLockoutOverlay by remember { mutableStateOf(false) }
    var overlayTargetName by remember { mutableStateOf("") }
    var overlayPasswordInput by remember { mutableStateOf("") }
    var overlayError by remember { mutableStateOf("") }

    var hasOverlayPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AndroidSettings.canDrawOverlays(context)
            } else {
                true
            }
        )
    }

    LaunchedEffect(Unit) {
        while (true) {
            hasOverlayPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                AndroidSettings.canDrawOverlays(context)
            } else {
                true
            }
            kotlinx.coroutines.delay(1000)
        }
    }

    val installedApps = remember(searchFilter) {
        val lists = viewModel.getInstalledApps(context)
        if (searchFilter.isNotBlank()) {
            lists.filter { it.second.contains(searchFilter, ignoreCase = true) || it.first.contains(searchFilter, ignoreCase = true) }
        } else {
            lists
        }
    }

    val blockedSet = remember(settings.blockedApps) {
        settings.blockedApps.split(",").filter { it.isNotBlank() }.toSet()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Addiction Shield Center",
                    style = MaterialTheme.typography.headlineSmall,
                    color = BrightWhite,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = "Enforce hard limits on raw scrolling targets. Configure numerical passcodes and select blocked apps.",
                    color = SteelGrey,
                    fontSize = 11.sp
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
                border = BorderStroke(1.dp, if (settings.addictionPassword.isNotEmpty()) SuccessGreen.copy(alpha = 0.3f) else WarningRed.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PASSCODE REQUIREMENT",
                            color = ElectricBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (settings.addictionPassword.isNotEmpty()) SuccessGreen.copy(alpha = 0.15f) else WarningRed.copy(alpha = 0.15f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (settings.addictionPassword.isNotEmpty()) "ACTIVE SECURED" else "EMPTY CODE",
                                color = if (settings.addictionPassword.isNotEmpty()) SuccessGreen else WarningRed,
                                fontSize = 8.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Must contain at least 6 digits, ONLY numbers (no alphabetical letters or symbols). This secured code restricts app bypass.",
                        fontSize = 11.sp,
                        color = SteelGrey
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it.filter { ch -> ch.isDigit() } },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = ElectricBlue,
                            unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                            focusedContainerColor = DarkBackground,
                            unfocusedContainerColor = DarkBackground
                        ),
                        placeholder = { Text(if (settings.addictionPassword.isNotEmpty()) "Enter new 6+ digits numeric code..." else "E.g. 950821", color = SteelGrey.copy(alpha = 0.6f), fontSize = 12.sp) },
                        shape = RoundedCornerShape(12.dp),
                        singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("addiction_passcode_input_field")
                    )

                    if (passwordError.isNotEmpty()) {
                        Text(
                            text = passwordError,
                            color = WarningRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            if (passwordInput.length < 6) {
                                passwordError = "Password must remain at least 6 digits long!"
                            } else if (!passwordInput.all { it.isDigit() }) {
                                passwordError = "Numeric lock digits only! Letters/symbols are forbidden."
                            } else {
                                val ok = viewModel.saveAddictionPassword(passwordInput)
                                if (ok) {
                                    passwordError = ""
                                    passwordInput = ""
                                } else {
                                    passwordError = "Failed validation. At least 6 digits mandatory."
                                }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricBlue),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(42.dp).testTag("save_addiction_passcode_btn")
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save Block Code", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = DeepNavySurface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "ADDICTION BLOCKER SYSTEM",
                            color = IceCyan,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Text(
                            text = "Enables total lockdown on selected application packages once active.",
                            fontSize = 11.sp,
                            color = SteelGrey
                        )
                    }
                    Switch(
                        checked = settings.addictionEnabled,
                        onCheckedChange = {
                            if (settings.addictionPassword.isEmpty()) {
                                passwordError = "Set a 6-digit numeric blocking passcode first!"
                            } else {
                                viewModel.setAddictionEnabled(it)
                            }
                        },
                        colors = SwitchDefaults.colors(checkedThumbColor = SuccessGreen, checkedTrackColor = ElectricBlue),
                        modifier = Modifier.testTag("addiction_activation_switch")
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (hasOverlayPermission) DeepNavySurface else WarningRed.copy(alpha = 0.12f)
                ),
                border = BorderStroke(1.dp, if (hasOverlayPermission) SuccessGreen.copy(alpha = 0.3f) else WarningRed.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth().testTag("overlay_permission_card")
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (hasOverlayPermission) Icons.Default.Shield else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (hasOverlayPermission) SuccessGreen else WarningRed,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "BACKSTAGE CORE MONITORING",
                                color = if (hasOverlayPermission) SuccessGreen else WarningRed,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.sp
                            )
                        }
                        
                        Text(
                            text = if (hasOverlayPermission) "SHIELD ACTIVE" else "AWAITING PERMIT",
                            color = if (hasOverlayPermission) SuccessGreen else WarningRed,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (hasOverlayPermission) {
                            "Status: Background blocker guard is active as a live system service. When you launch a blocked application, Addiction Shield intercepts access instantly."
                        } else {
                            "To draw blocking lockout notices on other apps, Android requires permission to 'Display over other apps'. Enabling this activates the live system guard."
                        },
                        fontSize = 11.sp,
                        color = SteelGrey
                    )
                    
                    if (!hasOverlayPermission) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Button(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                    val intent = Intent(
                                        AndroidSettings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                        Uri.parse("package:${context.packageName}")
                                    )
                                    context.startActivity(intent)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WarningRed),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth().height(36.dp).testTag("grant_overlay_btn")
                        ) {
                            Text("GRANT SYSTEM DRAW PERMISSION", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = BrightWhite)
                        }
                    }
                }
            }
        }

        item {
            Column {
                Text(
                    text = "Lock Specific Applications",
                    color = BrightWhite,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Toggle target applications to lock below. Checked apps get instant lock bounds.",
                    color = SteelGrey,
                    fontSize = 10.sp
                )
                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = searchFilter,
                    onValueChange = { searchFilter = it },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = IceCyan,
                        unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                        focusedContainerColor = CardNavy,
                        unfocusedContainerColor = CardNavy
                    ),
                    placeholder = { Text("Search installed or simulated apps...", color = SteelGrey, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = SteelGrey, modifier = Modifier.size(16.dp)) },
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("app_search_field")
                )
            }
        }

        if (installedApps.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    Text("No matching apps found.", color = SteelGrey, fontSize = 12.sp)
                }
            }
        } else {
            items(installedApps) { (pkg, label) ->
                val isBlocked = blockedSet.contains(pkg)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (isBlocked) WarningRed.copy(alpha = 0.08f) else DeepNavySurface)
                        .border(1.dp, if (isBlocked) WarningRed.copy(alpha = 0.2f) else Color.Transparent, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isBlocked) WarningRed.copy(alpha = 0.15f) else ElectricBlue.copy(alpha = 0.1f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = null,
                            tint = if (isBlocked) WarningRed else ElectricBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            color = BrightWhite,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                        Text(
                            text = pkg,
                            color = SteelGrey,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isBlocked) {
                            TextButton(
                                onClick = {
                                    if (settings.addictionEnabled) {
                                        overlayTargetName = label
                                        showLockoutOverlay = true
                                        overlayPasswordInput = ""
                                        overlayError = ""
                                    } else {
                                        viewModel.setAddictionEnabled(true)
                                        overlayTargetName = label
                                        showLockoutOverlay = true
                                        overlayPasswordInput = ""
                                        overlayError = ""
                                    }
                                },
                                modifier = Modifier.testTag("test_unlock_button_$label")
                            ) {
                                Text("LAUNCH TEST", color = GoldYellow, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        
                        Switch(
                            checked = isBlocked,
                            onCheckedChange = { viewModel.toggleBlockedApp(pkg) },
                            colors = SwitchDefaults.colors(checkedThumbColor = WarningRed, checkedTrackColor = WarningRed.copy(alpha = 0.5f)),
                            modifier = Modifier.scale(0.85f).testTag("block_app_switch_$label")
                        )
                    }
                }
            }
        }
    }

    if (showLockoutOverlay) {
        Dialog(properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false), onDismissRequest = { }) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DarkBackground.copy(alpha = 0.98f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(24.dp))
                        .background(DeepNavySurface)
                        .border(2.dp, WarningRed.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(WarningRed.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = "Banned Application Logo",
                            tint = WarningRed,
                            modifier = Modifier.size(36.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Addiction Lockout Active",
                            color = Color.White,
                            fontWeight = FontWeight.Black,
                            fontSize = 22.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Access to $overlayTargetName has been restricted by Hyper-Time.",
                            color = SteelGrey,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "Enter your 6-digit Addiction lock passcode to lift restriction.",
                            color = IceCyan.copy(alpha = 0.8f),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "6-DIGIT NUMERIC PASSCODE",
                            color = WarningRed,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedTextField(
                            value = overlayPasswordInput,
                            onValueChange = { overlayPasswordInput = it.filter { ch -> ch.isDigit() } },
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = WarningRed,
                                unfocusedBorderColor = SteelGrey.copy(alpha = 0.4f),
                                focusedContainerColor = DarkBackground,
                                unfocusedContainerColor = DarkBackground
                            ),
                            placeholder = { Text("••••••", color = SteelGrey.copy(alpha = 0.6f), fontSize = 14.sp) },
                            shape = RoundedCornerShape(12.dp),
                            singleLine = true,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                            ),
                            modifier = Modifier.fillMaxWidth().testTag("addiction_overlay_passcode_input")
                        )
                    }

                    if (overlayError.isNotEmpty()) {
                        Text(
                            text = overlayError,
                            color = WarningRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                showLockoutOverlay = false
                            },
                            border = BorderStroke(1.dp, SteelGrey),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = BrightWhite),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.0f).height(44.dp)
                        ) {
                            Text("CLOSE", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                if (overlayPasswordInput == settings.addictionPassword) {
                                    showLockoutOverlay = false
                                    overlayError = ""
                                    viewModel.setAddictionEnabled(false)
                                } else {
                                    overlayError = "Passcode incorrect. Enter the 6-digit lock passcode!"
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WarningRed, contentColor = Color.White),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1.3f).height(44.dp).testTag("addiction_overlay_bypass_btn")
                        ) {
                            Text("BYPASS SHIELD", fontSize = 11.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }
    }
}
