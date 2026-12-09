package com.typemaster.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme()
            ) {
                TypeMasterHome()
            }
        }
    }
}

@Composable
private fun TypeMasterHome() {
    var selectedTab by remember { mutableStateOf("Dashboard") }
    val tabs = listOf("Dashboard", "Typing Test", "Practice", "Lessons", "Statistics", "Settings")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("TYPEMASTER", fontWeight = FontWeight.Bold)
                        Text("Offline Typing Tutor", style = MaterialTheme.typography.labelSmall)
                    }
                }
            )
        }
    ) { padding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight()
            ) {
                tabs.forEach { tab ->
                    NavigationRailItem(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        icon = {},
                        label = { Text(tab) }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = selectedTab,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Welcome to TYPEMASTER",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    "This is the starter project. The selected 89 features will be implemented in development phases."
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MetricCard("WPM", "--", Modifier.weight(1f))
                    MetricCard("Accuracy", "--", Modifier.weight(1f))
                    MetricCard("CPM", "--", Modifier.weight(1f))
                }
                Card {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Quick start", style = MaterialTheme.typography.titleMedium)
                        Text("The typing engine and feature screens will be added in the next development phase.")
                        Button(onClick = { selectedTab = "Typing Test" }) {
                            Text("Open Typing Test")
                        }
                    }
                }
                Card {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Project configuration", style = MaterialTheme.typography.titleMedium)
                        Text("Android Native • Kotlin • Jetpack Compose")
                        Text("English + বাংলা • Offline • Portrait + Landscape")
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(title, style = MaterialTheme.typography.labelMedium)
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }
    }
}
