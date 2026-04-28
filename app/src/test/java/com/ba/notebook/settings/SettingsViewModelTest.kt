package com.ba.notebook.settings

import app.cash.turbine.test
import com.ba.core.result.Result
import com.ba.domain.auth.model.UserInfo
import com.ba.domain.auth.usecase.DeleteAccountUseCase
import com.ba.domain.auth.usecase.ObserveGoogleUserUseCase
import com.ba.domain.auth.usecase.SignInWithGoogleIdTokenUseCase
import com.ba.domain.auth.usecase.SignOutUseCase
import com.ba.notebook.MainDispatcherRule
import com.ba.notebook.R
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val signedInUser = UserInfo(uid = "u1", email = "test@test.com", isAnonymous = false)

    private fun buildVm(
        observeGoogleUserUseCase: ObserveGoogleUserUseCase = mockk {
            every { this@mockk() } returns flowOf(signedInUser)
        },
        signInWithGoogleIdTokenUseCase: SignInWithGoogleIdTokenUseCase = mockk(relaxed = true),
        signOutUseCase: SignOutUseCase = mockk(relaxed = true),
        deleteAccountUseCase: DeleteAccountUseCase = mockk(relaxed = true)
    ) = SettingsViewModel(
        observeGoogleUserUseCase = observeGoogleUserUseCase,
        signInWithGoogleIdTokenUseCase = signInWithGoogleIdTokenUseCase,
        signOutUseCase = signOutUseCase,
        deleteAccountUseCase = deleteAccountUseCase
    )

    @Test
    fun signInSuccess_authUiStateIsNotInProgress() = runTest {
        val signInUseCase = mockk<SignInWithGoogleIdTokenUseCase> {
            coEvery { this@mockk("valid-token") } returns Result.Success(Unit)
        }
        val vm = buildVm(signInWithGoogleIdTokenUseCase = signInUseCase)
        vm.signInWithGoogleIdToken("valid-token")
        advanceUntilIdle()
        assertFalse(vm.authUiState.value.isInProgress)
        assertNull(vm.authUiState.value.errorMessageRes)
    }

    @Test
    fun signInError_setsErrorMessageRes() = runTest {
        val signInUseCase = mockk<SignInWithGoogleIdTokenUseCase> {
            coEvery { this@mockk(any()) } returns Result.Error(message = "Auth failed")
        }
        val vm = buildVm(signInWithGoogleIdTokenUseCase = signInUseCase)
        vm.signInWithGoogleIdToken("bad-token")
        advanceUntilIdle()
        assertFalse(vm.authUiState.value.isInProgress)
        assertNotNull(vm.authUiState.value.errorMessageRes)
    }

    @Test
    fun confirmSignOutSuccess_authUiStateIsNotInProgress() = runTest {
        val signOutUseCase = mockk<SignOutUseCase> {
            coEvery { this@mockk(Unit) } returns Result.Success(Unit)
        }
        val vm = buildVm(signOutUseCase = signOutUseCase)
        vm.confirmSignOut()
        advanceUntilIdle()
        assertFalse(vm.authUiState.value.isInProgress)
        assertNull(vm.authUiState.value.errorMessageRes)
    }

    @Test
    fun confirmSignOutError_setsErrorMessageRes() = runTest {
        val signOutUseCase = mockk<SignOutUseCase> {
            coEvery { this@mockk(Unit) } returns Result.Error(message = "Sign out failed")
        }
        val vm = buildVm(signOutUseCase = signOutUseCase)
        vm.confirmSignOut()
        advanceUntilIdle()
        assertNotNull(vm.authUiState.value.errorMessageRes)
    }

    @Test
    fun requestSignOutConfirmation_setsConfirmationUiState() = runTest {
        val vm = buildVm()
        vm.requestSignOutConfirmation()
        val confirmation = vm.confirmationUiState.value
        assertNotNull(confirmation)
        assertTrue(confirmation!!.action is SettingsConfirmationAction.SignOut)
    }

    @Test
    fun dismissConfirmation_clearsConfirmationUiState() = runTest {
        val vm = buildVm()
        vm.requestSignOutConfirmation()
        vm.dismissConfirmation()
        assertNull(vm.confirmationUiState.value)
    }

    @Test
    fun requestDeleteAccountConfirmation_setsDeleteAccountAction() = runTest {
        val vm = buildVm()
        vm.requestDeleteAccountConfirmation()
        val confirmation = vm.confirmationUiState.value
        assertNotNull(confirmation)
        assertTrue(confirmation!!.action is SettingsConfirmationAction.DeleteAccount)
    }

    @Test
    fun reportAuthError_setsErrorMessageRes() = runTest {
        val vm = buildVm()
        vm.reportAuthError(R.string.auth_error_google_sign_in_failed)
        assertEquals(R.string.auth_error_google_sign_in_failed, vm.authUiState.value.errorMessageRes)
    }

    @Test
    fun clearAuthError_removesErrorMessageRes() = runTest {
        val vm = buildVm()
        vm.reportAuthError(R.string.auth_error_google_sign_in_failed)
        vm.clearAuthError()
        assertNull(vm.authUiState.value.errorMessageRes)
    }

    @Test
    fun onPrivacyPolicyClick_emitsOpenPrivacyPolicyEffect() = runTest {
        val vm = buildVm()
        vm.uiEffect.test {
            vm.onPrivacyPolicyClick()
            assertEquals(SettingsUiEffect.OpenPrivacyPolicy, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun onTermsClick_emitsOpenTermsEffect() = runTest {
        val vm = buildVm()
        vm.uiEffect.test {
            vm.onTermsClick()
            assertEquals(SettingsUiEffect.OpenTerms, awaitItem())
            cancelAndIgnoreRemainingEvents()
        }
    }
}
