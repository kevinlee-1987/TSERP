package com.tserp.pda.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tserp.pda.data.auth.AuthRepository
import com.tserp.pda.data.network.BizException
import com.tserp.pda.data.session.SessionStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionStore: SessionStore,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = false,
        val error: String? = null,
        val loggedIn: Boolean = false,
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState

    val serverUrl: StateFlow<String> = sessionStore.serverUrl
        .stateIn(viewModelScope, SharingStarted.Eagerly, SessionStore.DEFAULT_SERVER_URL)

    fun saveServerUrl(url: String) {
        viewModelScope.launch { sessionStore.saveServerUrl(url) }
    }

    fun login(username: String, password: String) {
        if (username.isBlank() || password.isBlank()) {
            _uiState.value = UiState(error = "请输入工号和密码")
            return
        }
        _uiState.value = UiState(loading = true)
        viewModelScope.launch {
            runCatching { authRepository.login(username.trim(), password) }
                .onSuccess { _uiState.value = UiState(loggedIn = true) }
                .onFailure { e ->
                    val msg = if (e is BizException) e.message else "连接服务器失败: ${e.message}"
                    _uiState.value = UiState(error = msg)
                }
        }
    }
}
