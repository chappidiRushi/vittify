package com.reddy.vittify.presentation.ui.features.settings.applock

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.fragment.app.FragmentActivity
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.R
import com.reddy.vittify.domain.security.BiometricCapability
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyBannerTone
import com.reddy.vittify.presentation.ui.components.feedback.VittifyInlineBanner
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.icons.Padlock
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLockScreen(
    modifier: Modifier = Modifier,
    onUnlocked: () -> Unit,
    appLockViewModel: AppLockViewModel = hiltViewModel()
) {
    val uiState by appLockViewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes

    BackHandler(enabled = true) {}

    LaunchedEffect(Unit) {
        if (uiState.canUseBiometric && context is FragmentActivity) {
            appLockViewModel.triggerAuthentication(context)
        }
    }

    LaunchedEffect(uiState.authenticationSucceeded) {
        if (uiState.authenticationSucceeded) {
            appLockViewModel.resetAuthenticationSucceeded()
            onUnlocked()
        }
    }

    VittifyScreenScaffold(
        modifier = modifier,
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = stringResource(R.string.app_lock),
                    showBackButton = false
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(spacing.section),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth()
            ) {
                VittifyCategoryBadge(
                    iconSpec = VittifyIconSpec.Vector(Iconax.Padlock),
                    tone = VittifyBadgeTone.BLUE,
                    badgeShape = VittifyBadgeShape.Squircle,
                    badgeSize = sizes.emptyIllustration,
                    iconSize = sizes.avatarMd,
                    contentDescription = stringResource(R.string.app_locked_title)
                )

                Spacer(modifier = Modifier.height(spacing.hero))

                Text(
                    text = stringResource(R.string.app_locked_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(spacing.compact))

                Text(
                    text = stringResource(R.string.authenticate_desc),
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(spacing.hero))

                uiState.authenticationError?.let { errorMsg ->
                    VittifyInlineBanner(
                        message = errorMsg,
                        tone = VittifyBannerTone.Error,
                        icon = Iconax.Padlock,
                        onDismiss = appLockViewModel::clearAuthError,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(spacing.standard))
                }

                when (uiState.biometricCapability) {
                    BiometricCapability.Available -> {
                        VittifyButton(
                            text = stringResource(R.string.unlock),
                            variant = VittifyButtonVariant.Primary,
                            size = VittifyButtonSize.Large,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (context is FragmentActivity) {
                                    appLockViewModel.clearAuthError()
                                    appLockViewModel.triggerAuthentication(context)
                                }
                            }
                        )
                    }
                    else -> {
                        VittifyInlineBanner(
                            title = stringResource(R.string.biometric_unavailable_title),
                            message = "${uiState.biometricCapability.getErrorMessage()}\n${stringResource(R.string.biometric_setup_desc)}",
                            tone = VittifyBannerTone.Error,
                            icon = Iconax.Padlock,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Spacer(modifier = Modifier.height(spacing.standard))

                Text(
                    text = stringResource(
                        R.string.data_protected_format,
                        when (uiState.timeoutMinutes) {
                            0 -> stringResource(R.string.immediate_locking)
                            else -> stringResource(R.string.minute_timeout_format, uiState.timeoutMinutes)
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
