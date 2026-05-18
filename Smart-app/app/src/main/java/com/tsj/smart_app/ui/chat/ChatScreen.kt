package com.tsj.smart_app.ui.chat

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tsj.smart_app.executor.ExecutorReceipt
import com.tsj.smart_app.ui.review.ReviewSheet

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    onOpenSettings: () -> Unit = {},
    viewModel: ChatViewModel = hiltViewModel(),
) {
    val turns by viewModel.turns.collectAsState()
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var recording by remember { mutableStateOf(false) }
    var reviewOpen by remember { mutableStateOf(false) }
    var pendingRecord by remember { mutableStateOf(false) }

    // RECORD_AUDIO is a runtime permission on API 23+. MediaRecorder.setAudioSource(MIC)
    // crashes the process on the first call if it isn't granted, so we gate the mic
    // button behind a permission request. Mirrors the CaptureSheet gate.
    val recordPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted && pendingRecord) {
                viewModel.startVoice()
                recording = true
            }
            pendingRecord = false
        }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Smart-app") },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        bottomBar = {
            BottomAppBar { ChatComposer(
                draft = draft,
                onDraftChange = { draft = it },
                recording = recording,
                onToggleRecord = {
                    if (recording) {
                        viewModel.stopVoice(); recording = false
                    } else {
                        val granted = ContextCompat.checkSelfPermission(
                            context, Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            viewModel.startVoice(); recording = true
                        } else {
                            pendingRecord = true
                            recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                onSend = { viewModel.submitText(draft); draft = "" },
            ) }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(8.dp),
        ) {
            items(turns, key = { it.id }) { turn ->
                TurnView(turn, onOpenReview = { reviewOpen = true })
            }
        }
    }
    if (reviewOpen) ReviewSheet(onDismiss = { reviewOpen = false })
}

@Composable
private fun RowScope.ChatComposer(
    draft: String,
    onDraftChange: (String) -> Unit,
    recording: Boolean,
    onToggleRecord: () -> Unit,
    onSend: () -> Unit,
) {
    OutlinedTextField(
        value = draft, onValueChange = onDraftChange,
        placeholder = { Text("Speak or type…") },
        modifier = Modifier.weight(1f).padding(8.dp),
    )
    IconButton(onClick = onToggleRecord) {
        Icon(Icons.Default.Mic, contentDescription = if (recording) "Stop" else "Record")
    }
    IconButton(onClick = onSend, enabled = draft.isNotBlank()) {
        Icon(Icons.Default.Send, contentDescription = "Send")
    }
}

@Composable
private fun TurnView(turn: ChatTurn, onOpenReview: () -> Unit) {
    when (turn) {
        is ChatTurn.User           -> Card(Modifier.fillMaxWidth().padding(4.dp)) {
            Column(Modifier.padding(8.dp)) {
                Text("You", style = MaterialTheme.typography.labelSmall)
                Text(turn.text)
                TextButton(onClick = onOpenReview) { Text("Review classification") }
            }
        }
        is ChatTurn.AssistantAnswer -> Card(Modifier.fillMaxWidth().padding(4.dp)) {
            Column(Modifier.padding(8.dp)) {
                Text("Smart-app", style = MaterialTheme.typography.labelSmall)
                Text(turn.answer.text)
                turn.answer.citations.forEach { c ->
                    TextButton(onClick = { /* open the markdown file via Intent.ACTION_VIEW (TODO) */ }) {
                        Text("[${c.pagePath}]", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        is ChatTurn.Receipt        -> when (val r = turn.receipt) {
            is ExecutorReceipt.EventCreated ->
                AssistChip(onClick = {}, label = { Text("📅 ${r.title} @ ${r.startIso}") })
            is ExecutorReceipt.TaskCreated  ->
                AssistChip(onClick = {}, label = { Text("☑ Task saved: ${r.taskFile.substringAfterLast('/')}") })
            is ExecutorReceipt.PassThrough  -> { /* filed silently; visible in wiki */ }
        }
    }
}
