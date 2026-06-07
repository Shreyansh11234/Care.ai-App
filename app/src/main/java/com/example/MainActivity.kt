package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.room.Room
import com.example.db.AppDatabase
import com.example.db.DiagnosisRepository
import com.example.ui.CareAppContent
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.DiagnosisViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize Room DB and Repository
        val database = Room.databaseBuilder(
            applicationContext,
            AppDatabase::class.java,
            "careai_database"
        ).build()

        val repository = DiagnosisRepository(database.diagnosisDao())

        // Custom factory for ViewModel injection lacking heavy DI systems
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DiagnosisViewModel(repository) as T
            }
        }

        val viewModel = ViewModelProvider(this, factory)[DiagnosisViewModel::class.java]

        setContent {
            MyApplicationTheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        CareAppContent(viewModel = viewModel)
                    }
                }
            }
        }
    }
}
