package com.tsj.smart_app.ui.onboarding

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import java.io.File

@Composable
fun OnboardingScreen(
    onDone: () -> Unit,
    viewModel: OnboardingViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val ctx = LocalContext.current

    LaunchedEffect(state) { if (state is OnboardingState.Done) onDone() }

    Column(
        Modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        when (val s = state) {
            OnboardingState.PrivacyDisclosure -> {
                Text("Welcome to Smart-app", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Smart-app runs entirely on this device.\n\n" +
                        "• Voice, text, and the wiki you build stay on the phone.\n" +
                        "• No accounts, no cloud, no telemetry.\n" +
                        "• The only network access is the one-time download of the AI models, next.\n\n" +
                        "Your wiki lives at: " + ctx.modelDir().parentFile?.absolutePath + "/Documents/Smart-app",
                )
                Button(onClick = { viewModel.acceptPrivacy() }) { Text("Got it") }
            }
            OnboardingState.ReadyToDownload -> {
                Text("Download AI models", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "This is a one-time ~2.6 GB download (Gemma 4 E2B + EmbeddingGemma). " +
                        "Wi-Fi is recommended.\n\n" +
                        "Higher-quality reasoning needs another ~3.7 GB download on first use — " +
                        "you can do it later.",
                )
                Button(onClick = { viewModel.startDownload() }) { Text("Download on Wi-Fi") }
            }
            is OnboardingState.Downloading -> {
                Text("Downloading ${s.modelId}", style = MaterialTheme.typography.titleMedium)
                LinearProgressIndicator(
                    progress = { s.progress },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("${(s.progress * 100).toInt()}%")
            }
            is OnboardingState.Failed -> {
                Text(
                    "Download failed: ${s.msg}",
                    color = MaterialTheme.colorScheme.error,
                )
                Button(onClick = { viewModel.startDownload() }) { Text("Retry") }
            }
            OnboardingState.Done -> { /* parent navigates */ }
        }
    }
}

private fun Context.modelDir(): File = File(filesDir, "smart-app/models").apply { mkdirs() }
