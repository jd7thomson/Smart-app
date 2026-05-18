package com.tsj.smart_app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tsj.smart_app.settings.SettingsRepository
import com.tsj.smart_app.storage.WikiStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repo: SettingsRepository,
    private val wikiStore: WikiStore,
) : ViewModel() {

    val paused: StateFlow<Boolean> =
        repo.isPaused().stateIn(viewModelScope, SharingStarted.Eagerly, false)
    val preferE4B: StateFlow<Boolean> =
        repo.preferE4BFlow().stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val storagePath: String = wikiStore.rootPath

    fun togglePause() { viewModelScope.launch { repo.setPaused(!paused.value) } }
    fun toggleE4B()   { viewModelScope.launch { repo.setPreferE4B(!preferE4B.value) } }
}
