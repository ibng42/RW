package com.ibng.typemaster

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.ibng.typemaster.navigation.TypeMasterApp
import com.ibng.typemaster.data.preferences.AppPreferences
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ibng.typemaster.ui.theme.TypeMasterTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by AppPreferences(applicationContext).settings.collectAsStateWithLifecycle(initialValue = com.ibng.typemaster.data.preferences.AppSettings())
            TypeMasterTheme(themeMode = settings.theme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    TypeMasterApp()
                }
            }
        }
    }
}
