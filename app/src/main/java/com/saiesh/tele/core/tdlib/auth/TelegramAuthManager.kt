package com.saiesh.tele.core.tdlib.auth

import android.content.Context
import android.os.Build
import android.util.Log
import com.saiesh.tele.BuildConfig
import com.saiesh.tele.R
import com.saiesh.tele.core.tdlib.TdLibClient
import com.saiesh.tele.data.store.ApiCredentialsStore
import com.saiesh.tele.domain.model.AuthStep
import com.saiesh.tele.domain.model.AuthUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.drinkless.tdlib.TdApi
import java.io.File

class TelegramAuthManager(
    private val context: Context,
) {
    private companion object {
        const val TAG = "TelegramAuthManager"
    }

    private val _uiState = MutableStateFlow(AuthUiState(isLoading = true))
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val client = TdLibClient.client
    private val credentialsStore = ApiCredentialsStore(context)

    private var updateHandlerRef: ((TdApi.Object?) -> Unit)? = null
    private var errorHandlerRef: ((Throwable?) -> Unit)? = null
    private var pendingApiId: String? = null
    private var pendingApiHash: String? = null

    @Volatile private var parametersInFlight = false

    init {
        val updateHandler: (TdApi.Object?) -> Unit = ::handleUpdate
        val errorHandler: (Throwable?) -> Unit = ::handleError
        updateHandlerRef = updateHandler
        errorHandlerRef = errorHandler
        TdLibClient.addUpdateHandler(updateHandler)
        TdLibClient.addErrorHandler(errorHandler)
        client.send(TdApi.GetAuthorizationState()) { result ->
            when (result) {
                is TdApi.AuthorizationState -> handleAuthState(result)
                else -> handleResult(result)
            }
        }
    }

    fun submitPhone(phone: String) = submitAction(TdApi.SetAuthenticationPhoneNumber(phone, null))

    fun submitCode(code: String) = submitAction(TdApi.CheckAuthenticationCode(code))

    fun submitPassword(password: String) = submitAction(TdApi.CheckAuthenticationPassword(password))

    private fun submitAction(request: TdApi.Function<*>) {
        _uiState.update { it.copy(isLoading = true, message = null) }
        client.send(request) { result -> handleResult(result) }
    }

    fun submitApiKeys(
        apiId: String,
        apiHash: String,
    ) {
        pendingApiId = apiId.trim()
        pendingApiHash = apiHash.trim()
        _uiState.update { it.copy(apiId = apiId, apiHash = apiHash, isLoading = true, message = null) }
        client.send(TdApi.GetAuthorizationState()) { result ->
            when (result) {
                is TdApi.AuthorizationState -> handleAuthState(result)
                else -> handleResult(result)
            }
        }
    }

    private fun handleUpdate(update: TdApi.Object?) {
        when (update) {
            is TdApi.UpdateAuthorizationState -> handleAuthState(update.authorizationState)
        }
    }

    private fun handleAuthState(state: TdApi.AuthorizationState?) {
        Log.d(TAG, "Auth state: ${state?.javaClass?.simpleName}")
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                if (!parametersInFlight) {
                    setTdlibParameters()
                }
            }

            is TdApi.AuthorizationStateWaitEmailAddress,
            is TdApi.AuthorizationStateWaitRegistration,
            -> {
                _uiState.update {
                    it.copy(
                        message = context.getString(R.string.msg_additional_verification),
                        isLoading = false,
                    )
                }
            }

            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _uiState.update { it.copy(step = AuthStep.EnterPhone, isLoading = false) }
            }

            is TdApi.AuthorizationStateWaitCode -> {
                _uiState.update { it.copy(step = AuthStep.EnterCode, isLoading = false) }
            }

            is TdApi.AuthorizationStateWaitPassword -> {
                _uiState.update { it.copy(step = AuthStep.EnterPassword, isLoading = false) }
            }

            is TdApi.AuthorizationStateReady -> {
                _uiState.update { it.copy(step = AuthStep.Authorized, isLoading = false) }
            }

            is TdApi.AuthorizationStateLoggingOut -> {
                _uiState.update { it.copy(message = context.getString(R.string.msg_logging_out), isLoading = true) }
            }

            is TdApi.AuthorizationStateClosing -> {
                _uiState.update { it.copy(message = context.getString(R.string.msg_closing_session), isLoading = true) }
            }

            is TdApi.AuthorizationStateClosed -> {
                _uiState.update { it.copy(message = context.getString(R.string.msg_session_closed), isLoading = false) }
            }

            else -> {}
        }
    }

    private fun handleResult(result: TdApi.Object?) {
        if (result is TdApi.Error) {
            Log.e(TAG, "Auth error: ${result.code} ${result.message}")
            _uiState.update { state ->
                state.copy(message = result.message, isLoading = false)
            }
        }
    }

    private fun handleError(t: Throwable?) {
        Log.e(TAG, "TDLib error", t)
        _uiState.update { state ->
            state.copy(message = t?.message ?: "TDLib error", isLoading = false)
        }
    }

    private fun setTdlibParameters() {
        val storedApiId = pendingApiId ?: credentialsStore.getApiId()
        val storedApiHash = pendingApiHash ?: credentialsStore.getApiHash()
        val apiId = storedApiId?.toIntOrNull() ?: 0
        val apiHash = storedApiHash.orEmpty()
        if (apiId == 0 || apiHash.isBlank()) {
            _uiState.update {
                it.copy(
                    step = AuthStep.EnterApiKeys,
                    apiId = storedApiId.orEmpty(),
                    apiHash = storedApiHash.orEmpty(),
                    message = context.getString(R.string.msg_enter_api_keys),
                    isLoading = false,
                )
            }
            return
        }
        parametersInFlight = true
        val databaseDir = File(context.filesDir, "tdlib").absolutePath
        val filesDir = File(context.filesDir, "tdlib_files").absolutePath

        val parameters =
            TdApi.SetTdlibParameters(
                false,
                databaseDir,
                filesDir,
                byteArrayOf(),
                true,
                true,
                true,
                false,
                apiId,
                apiHash,
                "en",
                "Android TV",
                Build.VERSION.RELEASE ?: "Android",
                BuildConfig.VERSION_NAME,
            )
        client.send(parameters) { result ->
            parametersInFlight = false
            if (result is TdApi.Ok) {
                val pendingId = pendingApiId
                val pendingHash = pendingApiHash
                if (!pendingId.isNullOrBlank() && !pendingHash.isNullOrBlank()) {
                    credentialsStore.save(pendingId, pendingHash)
                    pendingApiId = null
                    pendingApiHash = null
                }
            } else {
                handleResult(result)
            }
        }
    }

    fun cleanup() {
        updateHandlerRef?.let { TdLibClient.removeUpdateHandler(it) }
        errorHandlerRef?.let { TdLibClient.removeErrorHandler(it) }
        updateHandlerRef = null
        errorHandlerRef = null
    }
}
