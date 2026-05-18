package com.tsj.smart_app.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateUp: () -> Unit = {},
    onNavigateToModels: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val paused by viewModel.paused.collectAsState()
    val useE4B by viewModel.preferE4B.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onNavigateUp) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ListItem(
                headlineContent  = { Text("Pause AI") },
                supportingContent = {
                    Text(
                        if (paused) "Capture only — no triage / compilation / answers."
                        else "AI active.",
                    )
                },
                trailingContent  = {
                    Switch(checked = paused, onCheckedChange = { viewModel.togglePause() })
                },
            )

            ListItem(
                headlineContent  = { Text("Use Gemma 4 E4B for Compiler & Retriever") },
                supportingContent = {
                    Text(
                        if (useE4B) "ON — better reasoning, ~2.6 GB resident"
                        else "OFF — fall back to E2B everywhere (faster, lower quality)",
                    )
                },
                trailingContent  = {
                    Switch(checked = useE4B, onCheckedChange = { viewModel.toggleE4B() })
                },
            )

            ListItem(
                headlineContent = { Text("Search engine: Quick Search") },
                supportingContent = {
                    Text("Lexical (BM25) pre-filter with on-device LLM re-rank. Runs entirely offline, no model download required.")
                },
            )

            ListItem(
                headlineContent = {
                    Text(
                        "Smart Search (semantic, via EmbeddingGemma)",
                        color = Color.Gray,
                    )
                },
                supportingContent = {
                    Text("Coming in a later release.", color = Color.Gray)
                },
            )

            ListItem(
                headlineContent  = { Text("Models") },
                supportingContent = { Text("Browse and manage on-device models") },
                modifier = Modifier.clickable { onNavigateToModels() },
            )

            ListItem(
                headlineContent  = { Text("Wiki location") },
                supportingContent = { Text(viewModel.storagePath) },
            )

            Text(
                "Smart-app runs entirely on your device. After the initial model download, " +
                    "no data — voice, text, or wiki — leaves your phone.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}
