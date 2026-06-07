package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import com.example.data.AppDatabase
import com.example.data.ScreenTimeRepository
import com.example.ui.screens.AppNavigationWrapper
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.ScreenTimeViewModel
import com.example.ui.viewmodel.ScreenTimeViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize SQLite Room Database Singleton Layer
        val database = AppDatabase.getDatabase(this)
        val repository = ScreenTimeRepository(database, this)

        // Instantiate ViewModel using custom Factory parameter configuration
        val viewModelFactory = ScreenTimeViewModelFactory(repository, this)
        val viewModel = ViewModelProvider(this, viewModelFactory)[ScreenTimeViewModel::class.java]

        setContent {
            MyApplicationTheme {
                AppNavigationWrapper(viewModel = viewModel)
            }
        }
    }
}

