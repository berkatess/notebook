package com.ba.notebook.settings

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ba.core.result.Result
import com.ba.domain.auth.error.AuthError
import com.ba.domain.auth.usecase.DeleteAccountUseCase
import com.ba.domain.auth.usecase.ObserveGoogleUserUseCase
import com.ba.domain.auth.usecase.SignInWithGoogleIdTokenUseCase
import com.ba.domain.auth.usecase.SignOutUseCase
import com.ba.notebook.R
import com.ba.notebook.error.toMessageResOrNull
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsAuthUiState(
    val isInProgress: Boolean = false,
    @StringRes val errorMessageRes: Int? = null
)

data class SettingsConfirmationUiState(
    @StringRes val titleRes: Int,
    @StringRes val messageRes: Int,
    @StringRes val confirmTextRes: Int,
    @StringRes val dismissTextRes: Int,
    val action: SettingsConfirmationAction
)

sealed interface SettingsConfirmationAction {
    data object SignOut : SettingsConfirmationAction
    data object DeleteAccount : SettingsConfirmationAction
}

sealed interface DeleteAccountResult {
    data object Success : DeleteAccountResult
    data object RequiresRecentLogin : DeleteAccountResult
    data class Error(@StringRes val errorMessageRes: Int) : DeleteAccountResult
}

sealed interface SettingsUiEffect {
    data object OpenPrivacyPolicy : SettingsUiEffect
    data object OpenTerms : SettingsUiEffect
    data object SendFeedbackEmail : SettingsUiEffect
    data object OpenPlayStore : SettingsUiEffect
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val observeGoogleUserUseCase: ObserveGoogleUserUseCase,
    private val signInWithGoogleIdTokenUseCase: SignInWithGoogleIdTokenUseCase,
    private val signOutUseCase: SignOutUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase
) : ViewModel() {

    val user = observeGoogleUserUseCase()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _authUiState = MutableStateFlow(SettingsAuthUiState())
    val authUiState: StateFlow<SettingsAuthUiState> = _authUiState

    private val _confirmationUiState = MutableStateFlow<SettingsConfirmationUiState?>(null)
    val confirmationUiState: StateFlow<SettingsConfirmationUiState?> = _confirmationUiState

    private val _uiEffect = Channel<SettingsUiEffect>(Channel.BUFFERED)
    val uiEffect = _uiEffect.receiveAsFlow()

    fun reportAuthError(@StringRes messageRes: Int) {
        _authUiState.value = SettingsAuthUiState(
            isInProgress = false,
            errorMessageRes = messageRes
        )
    }

    fun clearAuthError() {
        _authUiState.value = _authUiState.value.copy(errorMessageRes = null)
    }

    fun requestSignOutConfirmation() {
        _confirmationUiState.value = SettingsConfirmationUiState(
            titleRes = R.string.settings_sign_out,
            messageRes = R.string.settings_sign_out_dialog_message,
            confirmTextRes = R.string.settings_sign_out,
            dismissTextRes = R.string.common_cancel,
            action = SettingsConfirmationAction.SignOut
        )
    }

    fun requestDeleteAccountConfirmation() {
        _confirmationUiState.value = SettingsConfirmationUiState(
            titleRes = R.string.settings_delete_account,
            messageRes = R.string.settings_delete_account_dialog_message,
            confirmTextRes = R.string.common_delete,
            dismissTextRes = R.string.common_cancel,
            action = SettingsConfirmationAction.DeleteAccount
        )
    }

    fun dismissConfirmation() {
        _confirmationUiState.value = null
    }

    fun onPrivacyPolicyClick() {
        viewModelScope.launch { _uiEffect.send(SettingsUiEffect.OpenPrivacyPolicy) }
    }

    fun onTermsClick() {
        viewModelScope.launch { _uiEffect.send(SettingsUiEffect.OpenTerms) }
    }

    fun onSendFeedbackClick() {
        viewModelScope.launch { _uiEffect.send(SettingsUiEffect.SendFeedbackEmail) }
    }

    fun onRateAppClick() {
        viewModelScope.launch { _uiEffect.send(SettingsUiEffect.OpenPlayStore) }
    }

    fun signInWithGoogleIdToken(idToken: String) = viewModelScope.launch {
        _authUiState.value = SettingsAuthUiState(isInProgress = true)

        when (val result = signInWithGoogleIdTokenUseCase(idToken)) {
            is Result.Success -> _authUiState.value = SettingsAuthUiState(isInProgress = false)

            is Result.Error -> _authUiState.value = SettingsAuthUiState(
                isInProgress = false,
                errorMessageRes = result.error.toMessageResOrNull()
                    ?: R.string.auth_error_google_sign_in_failed
            )

            Result.Loading -> Unit
        }
    }

    fun confirmSignOut() = viewModelScope.launch {
        _confirmationUiState.value = null
        _authUiState.value = SettingsAuthUiState(isInProgress = true)

        when (val result = signOutUseCase(Unit)) {
            is Result.Success -> _authUiState.value = SettingsAuthUiState(isInProgress = false)

            is Result.Error -> _authUiState.value = SettingsAuthUiState(
                isInProgress = false,
                errorMessageRes = result.error.toMessageResOrNull()
                    ?: R.string.auth_error_sign_out_failed
            )

            Result.Loading -> Unit
        }
    }

    suspend fun deleteAccountWithoutReauth(): DeleteAccountResult {
        _confirmationUiState.value = null
        _authUiState.value = SettingsAuthUiState(isInProgress = true)

        return when (val result = deleteAccountUseCase(DeleteAccountUseCase.Params(idToken = null))) {
            is Result.Success -> {
                _authUiState.value = SettingsAuthUiState(isInProgress = false)
                DeleteAccountResult.Success
            }

            is Result.Error -> {
                if (result.error == AuthError.RequiresRecentLogin) {
                    DeleteAccountResult.RequiresRecentLogin
                } else {
                    val msgRes = result.error.toMessageResOrNull()
                        ?: R.string.auth_error_delete_account_failed
                    _authUiState.value = SettingsAuthUiState(
                        isInProgress = false,
                        errorMessageRes = msgRes
                    )
                    DeleteAccountResult.Error(msgRes)
                }
            }

            Result.Loading -> DeleteAccountResult.Error(R.string.auth_error_delete_account_failed)
        }
    }

    fun deleteAccountWithReauth(idToken: String) = viewModelScope.launch {
        _authUiState.value = SettingsAuthUiState(isInProgress = true)

        when (val result = deleteAccountUseCase(DeleteAccountUseCase.Params(idToken = idToken))) {
            is Result.Success -> _authUiState.value = SettingsAuthUiState(isInProgress = false)

            is Result.Error -> _authUiState.value = SettingsAuthUiState(
                isInProgress = false,
                errorMessageRes = result.error.toMessageResOrNull()
                    ?: R.string.auth_error_delete_account_failed
            )

            Result.Loading -> Unit
        }
    }
}