package com.tsj.smart_app.ui.capture

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.tsj.smart_app.storage.RawItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureSheet(
    onDismiss: () -> Unit,
    onCaptured: (RawItem) -> Unit,
    viewModel: CaptureViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(state) {
        (state as? CaptureUiState.Done)?.let {
            onCaptured(it.item)
            viewModel.reset()
            onDismiss()
        }
    }

    var draft by remember { mutableStateOf("") }
    var pendingRecord by remember { mutableStateOf(false) }

    // RECORD_AUDIO is a runtime permission on API 23+. MediaRecorder.setAudioSource(MIC)
    // throws RuntimeException("setAudioSource failed.") on the first call if it's
    // not granted, so we must request it before the recorder is constructed.
    val recordPermissionLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted && pendingRecord) viewModel.startVoice()
            pendingRecord = false
        }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Capture", style = MaterialTheme.typography.titleLarge)

            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Type a thought…") },
                minLines = 3,
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { viewModel.captureText(draft); draft = "" },
                    enabled = draft.isNotBlank(),
                ) { Text("Save text") }

                when (state) {
                    CaptureUiState.Idle, is CaptureUiState.Done, is CaptureUiState.Error -> {
                        Button(onClick = {
                            val granted = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.RECORD_AUDIO,
                            ) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                viewModel.startVoice()
                            } else {
                                pendingRecord = true
                                recordPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }) { Text("● Record voice") }
                    }
                    CaptureUiState.Recording ->
                        Button(onClick = { viewModel.stopVoice() }) { Text("■ Stop") }
                }
            }

            (state as? CaptureUiState.Error)?.let {
                Text("Error: ${it.message}", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}
