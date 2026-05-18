package com.tsj.smart_app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsj.smart_app.ai.ModelRegistry
import com.tsj.smart_app.ai.ModelSpec
import com.tsj.smart_app.ai.toGalleryModel
import com.tsj.smart_app.data.DownloadRepository
import com.tsj.smart_app.data.ModelDownloadStatus
import com.tsj.smart_app.data.ModelDownloadStatusType
import com.tsj.smart_app.settings.SettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

sealed interface OnboardingState {
    data object PrivacyDisclosure : OnboardingState
    data object ReadyToDownload   : OnboardingState
    data class Downloading(val modelId: String, val progress: Float) : OnboardingState
    data class Failed(val msg: String) : OnboardingState
    data object Done : OnboardingState
}

/**
 * Two-tier model download on first launch:
 *
 * 1. **Gemma 4 E2B** (~2.4 GB) — eager. Required by Triage / Executor /
 *    PageSummariser / Retriever re-rank. Without this, capture cannot leave
 *    the inbox and queries cannot be ranked.
 *
 * **Gemma 4 E4B** (~3.7 GB) is intentionally NOT downloaded here. The first
 * Compiler / Retriever synthesis call will lazy-download via
 * [com.tsj.smart_app.ai.GalleryModelHandle.ensureLoaded] using the same
 * WorkManager-backed [DownloadRepository]. A follow-up slice should surface
 * that background download in the UI.
 *
 * **EmbeddingGemma 300M** is intentionally NOT downloaded here — it lives in
 * a gated HF repo (returns 401 without an HF token) and the embedding-based
 * retrieval path is deferred to a later slice (see spec
 * `docs/superpowers/specs/2026-05-18-bm25-rerank-retrieval-design.md`).
 *
 * Total eager footprint: ~2.4 GB.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val downloadRepository: DownloadRepository,
    private val settings: SettingsRepository,
) : ViewModel() {

    private val _state = MutableStateFlow<OnboardingState>(OnboardingState.PrivacyDisclosure)
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    fun acceptPrivacy() { _state.value = OnboardingState.ReadyToDownload }

    fun startDownload() {
        viewModelScope.launch {
            val plan: List<Pair<ModelSpec, Boolean>> = listOf(
                ModelRegistry.GEMMA_4_E2B to true,
            )
            try {
                for ((spec, isLlm) in plan) {
                    downloadOne(spec, isLlm)
                }
                settings.setOnboarded()
                _state.value = OnboardingState.Done
            } catch (e: Throwable) {
                _state.value = OnboardingState.Failed(e.message ?: "download failed")
            }
        }
    }

    private suspend fun downloadOne(spec: ModelSpec, isLlm: Boolean) {
        val model = spec.toGalleryModel(isLlm = isLlm)
        suspendCancellableCoroutine<Unit> { cont ->
            downloadRepository.downloadModel(task = null, model = model) { _, status ->
                onStatus(spec, status) { result ->
                    if (!cont.isActive) return@onStatus
                    result.fold(
                        onSuccess = { cont.resume(Unit) },
                        onFailure = { cont.resumeWithException(it) },
                    )
                }
            }
        }
    }

    private fun onStatus(
        spec: ModelSpec,
        status: ModelDownloadStatus,
        complete: (Result<Unit>) -> Unit,
    ) {
        when (status.status) {
            ModelDownloadStatusType.IN_PROGRESS -> {
                val total = if (status.totalBytes > 0) status.totalBytes else spec.sizeBytes
                val progress = if (total > 0L) status.receivedBytes.toFloat() / total else 0f
                _state.value = OnboardingState.Downloading(spec.displayName, progress.coerceIn(0f, 1f))
            }
            ModelDownloadStatusType.UNZIPPING -> {
                _state.value = OnboardingState.Downloading(spec.displayName, 1f)
            }
            ModelDownloadStatusType.SUCCEEDED -> complete(Result.success(Unit))
            ModelDownloadStatusType.FAILED -> complete(
                Result.failure(RuntimeException(status.errorMessage.ifBlank { "download failed" }))
            )
            else -> Unit
        }
    }
}
