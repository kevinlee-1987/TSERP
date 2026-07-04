package com.tserp.pda.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.auth.AuthRepository
import com.tserp.pda.data.offline.OfflineQueue
import com.tserp.pda.data.session.SessionStore
import com.tserp.pda.scanner.ScannerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class HomeViewModel @Inject constructor(
    scannerManager: ScannerManager,
    sessionStore: SessionStore,
    offlineQueue: OfflineQueue,
    private val authRepository: AuthRepository,
) : ViewModel() {

    val realName: StateFlow<String> = sessionStore.realName
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val pendingCount: StateFlow<Int> = offlineQueue.pendingCount
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    /** 最近一次扫码结果（工作台回显，AC：键盘模式扫码回显字符串） */
    private val _lastScan = MutableStateFlow("")
    val lastScan: StateFlow<String> = _lastScan

    init {
        viewModelScope.launch {
            scannerManager.scanResults.collect { _lastScan.value = it }
        }
    }

    fun logout(onDone: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onDone()
        }
    }
}
