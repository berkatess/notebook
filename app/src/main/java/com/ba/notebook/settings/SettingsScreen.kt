package com.ba.notebook.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ba.domain.settings.model.ThemeMode
import com.ba.notebook.AppViewModel
import com.ba.notebook.BuildConfig
import com.ba.notebook.R
import com.ba.notebook.dialog.ConfirmDialog
import kotlinx.coroutines.launch

enum class ThemeModeUi {
    LIGHT, DARK
}

data class SettingsUserUi(
    val uid: String,
    val email: String?,
    val isAnonymous: Boolean
)

@Composable
fun SettingsRoute(
    onBackClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as ComponentActivity

    val appViewModel: AppViewModel = hiltViewModel(activity)
    val scope = rememberCoroutineScope()

    val themeModeDomain by appViewModel.themeMode.collectAsStateWithLifecycle()
    val userDomain by viewModel.user.collectAsStateWithLifecycle()
    val authUiState by viewModel.authUiState.collectAsStateWithLifecycle()
    val confirmationUiState by viewModel.confirmationUiState.collectAsStateWithLifecycle()

    val themeModeUi = themeModeDomain.toUi()
    val userUi = userDomain?.toUi()

    val credentialManager = remember(context) { CredentialManager.create(context) }
    val webClientId = remember(context) { context.getString(R.string.default_web_client_id) }

    val googleSignIn = GoogleCredentialManagerSignIn(
        credentialManager = credentialManager,
        webClientId = webClientId
    )

    LaunchedEffect(Unit) {
        viewModel.uiEffect.collect { effect ->
            when (effect) {
                SettingsUiEffect.OpenPrivacyPolicy -> {
                    openUrl(
                        context = context,
                        url = "https://sites.google.com/view/notebook-mobile-app/privacy-policy"
                    )
                }

                SettingsUiEffect.OpenTerms -> {
                    openUrl(
                        context = context,
                        url = "https://sites.google.com/view/notebook-mobile-app/terms-of-use"
                    )
                }

                SettingsUiEffect.SendFeedbackEmail -> {
                    sendFeedbackEmail(
                        context = context,
                        email = "berkatess39@gmail.com"
                    )
                }

                SettingsUiEffect.OpenPlayStore -> {
                    openPlayStore(
                        context = context,
                        packageName = context.packageName
                    )
                }
            }
        }
    }

    SettingsScreen(
        user = userUi,
        authState = authUiState,
        confirmationUiState = confirmationUiState,
        themeMode = themeModeUi,
        onBackClick = onBackClick,
        onGoogleSignInClick = { activityArg: Activity ->
            if (webClientId.isBlank()) {
                android.util.Log.e(
                    "AUTH",
                    "Missing default_web_client_id. Download an updated google-services.json from Firebase and ensure Google sign-in is enabled."
                )
                viewModel.reportAuthError(R.string.auth_error_missing_web_client_id)
                return@SettingsScreen
            }

            val idToken = runCatching { googleSignIn.getIdTokenForSignIn(activityArg) }
                .getOrElse {
                    android.util.Log.e("AUTH", "Failed to obtain Google ID token.", it)
                    viewModel.reportAuthError(R.string.auth_error_google_id_token_fetch_failed)
                    return@SettingsScreen
                }

            if (idToken.isBlank()) {
                android.util.Log.e(
                    "AUTH",
                    "Google ID token is empty. Check that you are using the Web client ID (default_web_client_id) and that SHA-1 is configured in Firebase/Google Cloud."
                )
                viewModel.reportAuthError(R.string.auth_error_google_id_token_empty)
                return@SettingsScreen
            }

            viewModel.signInWithGoogleIdToken(idToken)
        },
        onSignOutClick = viewModel::requestSignOutConfirmation,
        onDeleteAccountClick = viewModel::requestDeleteAccountConfirmation,
        onConfirmDialog = {
            when (confirmationUiState?.action) {
                SettingsConfirmationAction.SignOut -> {
                    viewModel.confirmSignOut()
                }

                SettingsConfirmationAction.DeleteAccount -> {
                    scope.launch {
                        viewModel.dismissConfirmation()
                        viewModel.clearAuthError()

                        when (viewModel.deleteAccountWithoutReauth()) {
                            DeleteAccountResult.Success -> return@launch

                            DeleteAccountResult.RequiresRecentLogin -> {
                                if (webClientId.isBlank()) {
                                    android.util.Log.e(
                                        "AUTH",
                                        "Missing default_web_client_id for re-authentication."
                                    )
                                    viewModel.reportAuthError(R.string.auth_error_missing_web_client_id)
                                    return@launch
                                }

                                val idToken = runCatching {
                                    googleSignIn.getIdTokenForDeleteAccount(activity)
                                }.getOrElse {
                                    android.util.Log.e(
                                        "AUTH",
                                        "Failed to obtain Google ID token for re-authentication.",
                                        it
                                    )
                                    viewModel.reportAuthError(R.string.auth_error_reauthentication_failed)
                                    return@launch
                                }

                                if (idToken.isBlank()) {
                                    android.util.Log.e(
                                        "AUTH",
                                        "Google ID token is empty during re-authentication."
                                    )
                                    viewModel.reportAuthError(R.string.auth_error_reauthentication_failed)
                                    return@launch
                                }

                                viewModel.deleteAccountWithReauth(idToken)
                            }

                            is DeleteAccountResult.Error -> return@launch
                        }
                    }
                }

                null -> Unit
            }
        },
        onDismissDialog = viewModel::dismissConfirmation,
        onThemeModeChange = { uiMode ->
            appViewModel.setThemeMode(uiMode.toDomain())
        },
        onPrivacyPolicyClick = viewModel::onPrivacyPolicyClick,
        onTermsClick = viewModel::onTermsClick,
        onFeedbackClick = viewModel::onSendFeedbackClick,
        onRateAppClick = viewModel::onRateAppClick,
        appVersionName = BuildConfig.VERSION_NAME
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    user: SettingsUserUi?,
    authState: SettingsAuthUiState,
    confirmationUiState: SettingsConfirmationUiState?,
    themeMode: ThemeModeUi,
    onBackClick: () -> Unit,
    onGoogleSignInClick: suspend (Activity) -> Unit,
    onSignOutClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
    onConfirmDialog: () -> Unit,
    onDismissDialog: () -> Unit,
    onThemeModeChange: (ThemeModeUi) -> Unit,
    onPrivacyPolicyClick: () -> Unit,
    onTermsClick: () -> Unit,
    onFeedbackClick: () -> Unit,
    onRateAppClick: () -> Unit,
    appVersionName: String,
    modifier: Modifier = Modifier
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard(
                title = stringResource(R.string.settings_section_account),
                leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) }
            ) {
                authState.errorMessageRes?.let { resId ->
                    Text(
                        text = stringResource(resId),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))
                }

                if (user == null || user.isAnonymous) {
                    Text(
                        text = stringResource(R.string.settings_account_guest_desc),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            scope.launch { activity?.let { onGoogleSignInClick(it) } }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !authState.isInProgress
                    ) {
                        Text(stringResource(R.string.settings_google_sign_in))
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = user.email
                                    ?: stringResource(R.string.settings_google_account_fallback),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AccountActionButton(
                            onClick = onSignOutClick,
                            enabled = !authState.isInProgress,
                            icon = Icons.Filled.Logout,
                            text = stringResource(R.string.settings_sign_out),
                            modifier = Modifier.weight(1f)
                        )

                        AccountActionButton(
                            onClick = onDeleteAccountClick,
                            enabled = !authState.isInProgress,
                            icon = Icons.Filled.Delete,
                            text = stringResource(R.string.settings_delete_account),
                            modifier = Modifier.weight(1f),
                            isDestructive = true
                        )
                    }

                    Text(
                        text = stringResource(R.string.settings_delete_account_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }

            SectionCard(
                title = stringResource(R.string.settings_section_appearance),
                leadingIcon = { Icon(Icons.Filled.Palette, contentDescription = null) }
            ) {
                SettingRow(
                    title = stringResource(R.string.settings_theme_title),
                    subtitle = when (themeMode) {
                        ThemeModeUi.LIGHT -> stringResource(R.string.settings_theme_light)
                        ThemeModeUi.DARK -> stringResource(R.string.settings_theme_dark)
                    },
                    trailing = {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = themeMode == ThemeModeUi.LIGHT,
                                onClick = { onThemeModeChange(ThemeModeUi.LIGHT) },
                                label = { Text(stringResource(R.string.settings_theme_light)) },
                                colors = FilterChipDefaults.filterChipColors()
                            )

                            FilterChip(
                                selected = themeMode == ThemeModeUi.DARK,
                                onClick = { onThemeModeChange(ThemeModeUi.DARK) },
                                label = { Text(stringResource(R.string.settings_theme_dark)) },
                                colors = FilterChipDefaults.filterChipColors()
                            )
                        }
                    }
                )
            }

            SectionCard(
                title = stringResource(R.string.settings_section_privacy_legal),
                leadingIcon = { Icon(Icons.Filled.PrivacyTip, contentDescription = null) }
            ) {
                SettingRow(
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = stringResource(R.string.settings_open_in_browser),
                    trailing = {
                        IconButton(onClick = onPrivacyPolicyClick) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null)
                        }
                    }
                )

                Divider(Modifier.padding(vertical = 6.dp))

                SettingRow(
                    title = stringResource(R.string.settings_terms),
                    subtitle = stringResource(R.string.settings_open_in_browser),
                    trailing = {
                        IconButton(onClick = onTermsClick) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null)
                        }
                    }
                )
            }

            SectionCard(
                title = stringResource(R.string.settings_section_app),
                leadingIcon = { Icon(Icons.Filled.RateReview, contentDescription = null) }
            ) {
                SettingRow(
                    title = stringResource(R.string.settings_version),
                    subtitle = appVersionName,
                    trailing = {}
                )

                Divider(Modifier.padding(vertical = 6.dp))

                SettingRow(
                    title = stringResource(R.string.settings_feedback),
                    subtitle = "berkatess39@gmail.com",
                    trailing = {
                        IconButton(onClick = onFeedbackClick) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null)
                        }
                    }
                )

                Divider(Modifier.padding(vertical = 6.dp))

                SettingRow(
                    title = stringResource(R.string.settings_rate_app),
                    subtitle = stringResource(R.string.settings_play_store),
                    trailing = {
                        IconButton(onClick = onRateAppClick) {
                            Icon(Icons.Filled.OpenInNew, contentDescription = null)
                        }
                    }
                )
            }
        }
    }

    confirmationUiState?.let { dialogState ->
        ConfirmDialog(
            title = stringResource(dialogState.titleRes),
            message = stringResource(dialogState.messageRes),
            confirmText = stringResource(dialogState.confirmTextRes),
            dismissText = stringResource(dialogState.dismissTextRes),
            onConfirm = onConfirmDialog,
            onDismiss = onDismissDialog
        )
    }
}

@Composable
private fun SectionCard(
    title: String,
    leadingIcon: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                leadingIcon()
                Spacer(Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            content()
        }
    }
}

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall
            )
        }
        trailing()
    }
}

@Composable
private fun AccountActionButton(
    onClick: () -> Unit,
    enabled: Boolean,
    icon: ImageVector,
    text: String,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false
) {
    val contentColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        contentPadding = PaddingValues(horizontal = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.wrapContentWidth()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = text,
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
}

private fun sendFeedbackEmail(context: Context, email: String) {
    val intent = Intent(Intent.ACTION_SENDTO).apply {
        data = Uri.parse("mailto:$email")
        putExtra(Intent.EXTRA_SUBJECT, "Feedback")
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
    }
}

private fun openPlayStore(context: Context, packageName: String) {
    val intent = Intent(
        Intent.ACTION_VIEW,
        Uri.parse("market://details?id=$packageName")
    ).apply {
        setPackage("com.android.vending")
    }

    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
        )
        context.startActivity(webIntent)
    }
}

private fun ThemeMode.toUi(): ThemeModeUi = when (this) {
    ThemeMode.LIGHT -> ThemeModeUi.LIGHT
    ThemeMode.DARK -> ThemeModeUi.DARK
}

private fun ThemeModeUi.toDomain(): ThemeMode = when (this) {
    ThemeModeUi.LIGHT -> ThemeMode.LIGHT
    ThemeModeUi.DARK -> ThemeMode.DARK
}

private fun com.ba.domain.auth.model.UserInfo.toUi(): SettingsUserUi {
    return SettingsUserUi(
        uid = uid,
        email = email,
        isAnonymous = isAnonymous
    )
}