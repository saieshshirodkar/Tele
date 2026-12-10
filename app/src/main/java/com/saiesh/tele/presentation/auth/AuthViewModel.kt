package com.saiesh.tele.presentation.auth

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.saiesh.tele.R
import com.saiesh.tele.core.tdlib.auth.TelegramAuthManager
import com.saiesh.tele.domain.model.AuthStep
import com.saiesh.tele.domain.model.AuthUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AuthViewModel(
    application: Application,
) : AndroidViewModel(application) {
    private val authManager = TelegramAuthManager(application)
    private val _uiState = MutableStateFlow(AuthUiState(isLoading = true))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private var apiFieldsLoaded = false

    init {
        viewModelScope.launch {
            authManager.uiState.collect { state ->
                _uiState.update { current ->
                    val takeApiFields = !apiFieldsLoaded && state.step == AuthStep.EnterApiKeys
                    if (takeApiFields) apiFieldsLoaded = true
                    current.copy(
                        step = state.step,
                        apiId = if (takeApiFields) state.apiId else current.apiId,
                        apiHash = if (takeApiFields) state.apiHash else current.apiHash,
                        message = state.message,
                        isLoading = state.isLoading,
                    )
                }
            }
        }
    }

    fun onPhoneChange(value: String) = updateField { it.copy(phone = value) }

    fun onApiIdChange(value: String) = updateField { it.copy(apiId = value) }

    fun onApiHashChange(value: String) = updateField { it.copy(apiHash = value) }

    fun onCodeChange(value: String) = updateField { it.copy(code = value) }

    fun onPasswordChange(value: String) = updateField { it.copy(password = value) }

    private fun updateField(transform: (AuthUiState) -> AuthUiState) {
        _uiState.update { transform(it).copy(message = null) }
    }

    private fun string(
        @StringRes resId: Int,
    ): String = getApplication<Application>().getString(resId)

    fun submitPhone() {
        val phone = _uiState.value.phone
        if (phone.isBlank()) {
            _uiState.update { it.copy(message = string(R.string.msg_enter_phone)) }
            return
        }
        authManager.submitPhone(phone)
    }

    fun submitApiKeys() {
        val apiId = _uiState.value.apiId.trim()
        val apiHash = _uiState.value.apiHash.trim()
        if (apiId.isBlank() || apiId.toIntOrNull() == null) {
            _uiState.update { it.copy(message = string(R.string.msg_enter_valid_api_id)) }
            return
        }
        if (apiHash.isBlank()) {
            _uiState.update { it.copy(message = string(R.string.msg_enter_valid_api_hash)) }
            return
        }
        authManager.submitApiKeys(apiId, apiHash)
    }

    fun submitCode() {
        val code = _uiState.value.code
        if (code.isBlank()) {
            _uiState.update { it.copy(message = string(R.string.msg_enter_code)) }
            return
        }
        _uiState.update { it.copy(code = "") }
        authManager.submitCode(code)
    }

    fun submitPassword() {
        val password = _uiState.value.password
        if (password.isBlank()) {
            _uiState.update { it.copy(message = string(R.string.msg_enter_2fa_password)) }
            return
        }
        _uiState.update { it.copy(password = "") }
        authManager.submitPassword(password)
    }

    override fun onCleared() {
        authManager.cleanup()
    }
}
