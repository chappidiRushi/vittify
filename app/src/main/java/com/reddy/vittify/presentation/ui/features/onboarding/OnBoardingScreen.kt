package com.reddy.vittify.presentation.ui.features.onboarding

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.reddy.vittify.R
import com.reddy.vittify.data.cloud.CloudFileInfo
import com.reddy.vittify.data.cloud.CloudProviderType
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButtonVariant
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStepProgressBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.features.accounts.AccountType
import com.reddy.vittify.presentation.ui.features.onboarding.steps.AccountCreationStep
import com.reddy.vittify.presentation.ui.features.onboarding.steps.DataRecoveryStep
import com.reddy.vittify.presentation.ui.features.onboarding.steps.PartnerSyncStep
import com.reddy.vittify.presentation.ui.features.onboarding.steps.PermissionsHubStep
import com.reddy.vittify.presentation.ui.features.onboarding.steps.ProfileSetupStep
import com.reddy.vittify.presentation.ui.features.onboarding.steps.TermsAndPrivacyStep
import com.reddy.vittify.presentation.ui.features.profile.EditProfileState
import com.reddy.vittify.presentation.ui.theme.VittifyTheme as AppVittifyTheme
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

private fun getP2pPermissions(): Array<String> {
    val list = mutableListOf<String>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        list.add(Manifest.permission.BLUETOOTH_SCAN)
        list.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        list.add(Manifest.permission.BLUETOOTH_CONNECT)
        list.add(Manifest.permission.NEARBY_WIFI_DEVICES)
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        list.add(Manifest.permission.BLUETOOTH_SCAN)
        list.add(Manifest.permission.BLUETOOTH_ADVERTISE)
        list.add(Manifest.permission.BLUETOOTH_CONNECT)
        list.add(Manifest.permission.ACCESS_FINE_LOCATION)
    } else {
        list.add(Manifest.permission.ACCESS_FINE_LOCATION)
    }
    return list.toTypedArray()
}

private fun getAllPermissions(): Array<String> = buildList {
    add(Manifest.permission.READ_SMS)
    add(Manifest.permission.RECEIVE_SMS)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
    addAll(getP2pPermissions())
    add(Manifest.permission.CAMERA)
}.distinct().toTypedArray()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnBoardingScreen(
    modifier: Modifier = Modifier,
    onOnBoardingComplete: () -> Unit,
    onNavigateToTerms: () -> Unit = {},
    onNavigateToPrivacy: () -> Unit = {},
    onBoardingViewModel: OnBoardingViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val layoutDirection = LocalLayoutDirection.current
    val uiState by onBoardingViewModel.uiState.collectAsStateWithLifecycle()
    val spacing = VittifyTheme.spacing
    val motion = VittifyTheme.motion

    BackHandler(enabled = uiState.currentStep > 1) {
        onBoardingViewModel.previousStep()
    }

    LaunchedEffect(uiState.onboardingFinished) {
        if (uiState.onboardingFinished) {
            onOnBoardingComplete()
        }
    }

    val gDriveSignInClient = remember(context) {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestScopes(Scope("https://www.googleapis.com/auth/drive.appdata"))
            .build()
        GoogleSignIn.getClient(context, options)
    }

    val gDriveSignInLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                onBoardingViewModel.handleGoogleSignInResult(account)
            } catch (e: ApiException) {
                Log.e("OnBoardingScreen", "Google Sign-In failed code=${e.statusCode}", e)
                onBoardingViewModel.showToast(context.getString(R.string.signin_failed_code_format, e.statusCode))
            }
        }
    }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        onBoardingViewModel.onSmsPermissionResult(permissions[Manifest.permission.READ_SMS] == true)
    }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onBoardingViewModel.onNotificationPermissionResult(granted)
    }

    val nearbyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        onBoardingViewModel.onNearbyPermissionResult(results.values.all { it })
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onBoardingViewModel.onCameraPermissionResult(granted)
    }

    val allPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        onBoardingViewModel.checkAllPermissions()
    }

    val stepTitle = when (uiState.currentStep) {
        1 -> stringResource(R.string.onboarding_welcome_step_title)
        2 -> stringResource(R.string.onboarding_permissions_step_title)
        3 -> stringResource(R.string.onboarding_restore_step_title)
        4 -> stringResource(R.string.onboarding_account_step_title)
        5 -> stringResource(R.string.onboarding_profile_step_title)
        6 -> stringResource(R.string.onboarding_partner_step_title)
        else -> ""
    }

    VittifyScreenScaffold(
        modifier = modifier,
        bottomPadding = spacing.none,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        topBar = {
            VittifyStepProgressBar(
                currentStep = uiState.currentStep,
                totalSteps = uiState.totalSteps,
                stepTitle = stepTitle,
                modifier = Modifier.statusBarsPadding(),
                leadingAction = if (uiState.currentStep > 1) {
                    {
                        VittifyIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                            variant = VittifyIconButtonVariant.Tonal,
                            onClick = onBoardingViewModel::previousStep
                        )
                    }
                } else null,
                trailingAction = null
            )
        }
    ) { innerPadding ->
        AnimatedContent(
            targetState = uiState.currentStep,
            transitionSpec = {
                if (motion.reducedMotion) {
                    fadeIn(motion.quickTweenFloatSpec) togetherWith fadeOut(motion.quickTweenFloatSpec)
                } else {
                    val isForward = targetState > initialState
                    val rtlFlip = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
                    val directionSign = (if (isForward) 1 else -1) * rtlFlip
                    val enterEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1.0f)
                    val exitEasing = CubicBezierEasing(0.3f, 0.0f, 0.8f, 0.15f)
                    val enterDurationMs = 360
                    val exitDurationMs = 220

                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = enterDurationMs, easing = enterEasing),
                        initialOffsetX = { width -> directionSign * (width * 0.30f).toInt() }
                    ) +
                        scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(durationMillis = enterDurationMs, easing = enterEasing)
                        ) +
                        fadeIn(
                            animationSpec = tween(
                                durationMillis = 240,
                                delayMillis = 80,
                                easing = LinearOutSlowInEasing
                            )
                        ) togetherWith
                        slideOutHorizontally(
                            animationSpec = tween(durationMillis = exitDurationMs, easing = exitEasing),
                            targetOffsetX = { width -> -directionSign * (width * 0.24f).toInt() }
                        ) +
                        scaleOut(
                            targetScale = 0.94f,
                            animationSpec = tween(durationMillis = exitDurationMs, easing = exitEasing)
                        ) +
                        fadeOut(
                            animationSpec = tween(
                                durationMillis = 120,
                                easing = FastOutLinearInEasing
                            )
                        ))
                        .using(SizeTransform(clip = false))
                }
            },
            label = "OnboardingStepTransition",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .navigationBarsPadding()
        ) { step ->
            when (step) {
                1 -> TermsAndPrivacyStep(
                    isAccepted = uiState.termsAccepted,
                    onAcceptToggle = onBoardingViewModel::toggleTermsAccepted,
                    onContinue = onBoardingViewModel::nextStep,
                    onViewTerms = onNavigateToTerms,
                    onViewPrivacy = onNavigateToPrivacy
                )

                2 -> PermissionsHubStep(
                    smsGranted = uiState.smsGranted,
                    notificationGranted = uiState.notificationGranted,
                    nearbyGranted = uiState.nearbyGranted,
                    cameraGranted = uiState.cameraGranted,
                    smsDenied = uiState.smsDenied,
                    notificationDenied = uiState.notificationDenied,
                    nearbyDenied = uiState.nearbyDenied,
                    cameraDenied = uiState.cameraDenied,
                    onRequestSms = {
                        smsPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.READ_SMS,
                                Manifest.permission.RECEIVE_SMS
                            )
                        )
                    },
                    onRequestNotification = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            onBoardingViewModel.onNotificationPermissionResult(true)
                        }
                    },
                    onRequestNearby = {
                        nearbyPermissionLauncher.launch(getP2pPermissions())
                    },
                    onRequestCamera = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onRequestAllPermissions = {
                        allPermissionsLauncher.launch(getAllPermissions())
                    },
                    onContinue = onBoardingViewModel::nextStep
                )

                3 -> DataRecoveryStep(
                    isGoogleDriveSignedIn = uiState.isGoogleDriveSignedIn,
                    googleDriveEmail = uiState.googleDriveEmail,
                    remoteSnapshots = uiState.remoteSnapshots,
                    isLoadingSnapshots = uiState.isLoadingSnapshots,
                    isRestoring = uiState.isRestoring,
                    restoreProgress = uiState.restoreProgress,
                    restoreStatusMessage = uiState.restoreStatusMessage,
                    isGeneratingSampleData = uiState.isGeneratingSampleData,
                    sampleDataProgress = uiState.sampleDataProgress,
                    sampleDataStatusMessage = uiState.sampleDataStatusMessage,
                    isSampleDataSeeded = uiState.isSampleDataSeeded,
                    showPassphraseDialog = uiState.showPassphraseDialog,
                    passphraseInput = uiState.passphraseInput,
                    onPassphraseChange = onBoardingViewModel::onPassphraseChange,
                    onConfirmPassphrase = onBoardingViewModel::confirmPassphrase,
                    onDismissPassphraseDialog = onBoardingViewModel::dismissPassphraseDialog,
                    onSignInGoogleDrive = {
                        gDriveSignInLauncher.launch(gDriveSignInClient.signInIntent)
                    },
                    onSignOutGoogleDrive = onBoardingViewModel::onGoogleDriveSignOut,
                    onRefreshSnapshots = onBoardingViewModel::loadRemoteSnapshots,
                    onRestoreSnapshot = onBoardingViewModel::restoreSnapshot,
                    onRestoreLocalBackup = onBoardingViewModel::restoreLocalBackup,
                    onGenerateRandomData = onBoardingViewModel::generateRandomData,
                    onClearRandomData = onBoardingViewModel::clearRandomData,
                    onSkip = onBoardingViewModel::nextStep
                )

                4 -> AccountCreationStep(
                    accountType = uiState.accountType,
                    accountName = uiState.manualAccountName,
                    balance = uiState.manualAccountBalance,
                    currency = uiState.selectedCurrency,
                    last4 = uiState.manualAccountLast4,
                    creditLimit = uiState.manualAccountCreditLimit,
                    selectedColorHex = uiState.selectedAccountColor,
                    selectedIconResId = uiState.selectedAccountIconRes,
                    errorMessage = uiState.accountErrorMessage,
                    onTypeChange = onBoardingViewModel::updateAccountType,
                    onNameChange = onBoardingViewModel::updateManualAccountName,
                    onBalanceChange = onBoardingViewModel::updateManualAccountBalance,
                    onCurrencyChange = onBoardingViewModel::updateSelectedCurrency,
                    onLast4Change = onBoardingViewModel::updateManualAccountLast4,
                    onCreditLimitChange = onBoardingViewModel::updateManualAccountCreditLimit,
                    onColorChange = onBoardingViewModel::updateSelectedAccountColor,
                    onSaveAndContinue = onBoardingViewModel::saveManualAccount,
                    onSkip = onBoardingViewModel::nextStep
                )

                5 -> ProfileSetupStep(
                    profileState = uiState.profileState,
                    onNameChange = onBoardingViewModel::onProfileNameChange,
                    onProfileImageChange = onBoardingViewModel::onProfileImageChange,
                    onBackgroundColorChange = onBoardingViewModel::onBackgroundColorChange,
                    onSaveProfile = onBoardingViewModel::saveProfile
                )

                6 -> PartnerSyncStep(
                    clusterId = uiState.clusterId,
                    pairingCode = uiState.pairingCode,
                    qrBitmap = uiState.qrBitmap,
                    isGeneratingQr = uiState.isGeneratingQr,
                    isPartnerPaired = uiState.isPartnerPaired,
                    partnerName = uiState.partnerName,
                    pairingInput = uiState.pairingInput,
                    onPairingInputChange = onBoardingViewModel::onPairingInputChange,
                    onApplyPairingCode = onBoardingViewModel::applyPairingInput,
                    onScanPartnerQrCamera = onBoardingViewModel::scanPartnerQrCamera,
                    onCopyCode = { code ->
                        context.getSystemService(ClipboardManager::class.java)
                            ?.setPrimaryClip(ClipData.newPlainText("Pairing Code", code))
                        onBoardingViewModel.showToast(context.getString(R.string.code_copied_toast))
                    },
                    onCompleteSetup = onBoardingViewModel::finishOnboarding,
                    onPairLater = onBoardingViewModel::finishOnboarding,
                    myDeviceName = uiState.myDeviceName,
                    showDeviceRenameDialog = uiState.showDeviceRenameDialog,
                    deviceNameInput = uiState.deviceNameInput,
                    onOpenDeviceRename = onBoardingViewModel::openDeviceRenameDialog,
                    onDismissDeviceRename = onBoardingViewModel::dismissDeviceRenameDialog,
                    onDeviceNameInputChange = onBoardingViewModel::updateDeviceNameInput,
                    onSaveDeviceName = onBoardingViewModel::saveDeviceName,
                    isDiscoveryActive = uiState.isPairingDiscoveryActive,
                    nearbyDevices = uiState.nearbyDevices,
                    incomingPairRequest = uiState.incomingPairRequest,
                    outgoingPairState = uiState.outgoingPairState,
                    pairingCodeError = uiState.pairingCodeError,
                    onDiscoveryStateChange = onBoardingViewModel::updateOnboardingPairingDiscovery,
                    onTapNearbyDevice = { device ->
                        onBoardingViewModel.requestNearbyPairing(device.endpointId)
                    },
                    onAcceptIncomingPair = onBoardingViewModel::acceptIncomingPair,
                    onRejectIncomingPair = onBoardingViewModel::rejectIncomingPair,
                    onCancelOutgoingPair = onBoardingViewModel::cancelOutgoingPair,
                    onDismissPairError = onBoardingViewModel::clearOutgoingPairError
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Step 1: Terms & Privacy")
@Composable
fun Step1TermsPreview() {
    AppVittifyTheme {
        TermsAndPrivacyStep(
            isAccepted = true,
            onAcceptToggle = {},
            onContinue = {}
        )
    }
}

@Preview(showBackground = true, name = "Step 2: Permissions Hub")
@Composable
fun Step2PermissionsPreview() {
    AppVittifyTheme {
        PermissionsHubStep(
            smsGranted = true,
            notificationGranted = false,
            nearbyGranted = true,
            cameraGranted = false,
            onRequestSms = {},
            onRequestNotification = {},
            onRequestNearby = {},
            onRequestCamera = {},
            onContinue = {}
        )
    }
}

@Preview(showBackground = true, name = "Step 3: Data Recovery")
@Composable
fun Step3DataRecoveryPreview() {
    AppVittifyTheme {
        DataRecoveryStep(
            isGoogleDriveSignedIn = true,
            googleDriveEmail = "rushi@example.com",
            remoteSnapshots = listOf(
                CloudFileInfo(
                    id = "snapshot-1",
                    name = "vittify-backup-2026.zip",
                    path = "/vittify-backup-2026.zip",
                    size = 524288,
                    lastModified = 0L,
                    providerType = CloudProviderType.GOOGLE_DRIVE
                )
            ),
            isLoadingSnapshots = false,
            isRestoring = false,
            restoreProgress = 0,
            restoreStatusMessage = null,
            showPassphraseDialog = false,
            passphraseInput = "",
            onPassphraseChange = {},
            onConfirmPassphrase = {},
            onDismissPassphraseDialog = {},
            onSignInGoogleDrive = {},
            onSignOutGoogleDrive = {},
            onRefreshSnapshots = {},
            onRestoreSnapshot = {},
            onRestoreLocalBackup = {},
            onSkip = {}
        )
    }
}

@Preview(showBackground = true, name = "Step 4: Primary Account Creation")
@Composable
fun Step4AccountCreationPreview() {
    AppVittifyTheme {
        AccountCreationStep(
            accountType = AccountType.SAVINGS,
            accountName = "HDFC Salary Account",
            balance = "45000.00",
            currency = "INR",
            last4 = "4821",
            creditLimit = "",
            selectedColorHex = "#33B5E5",
            selectedIconResId = R.drawable.type_finance_dollar_banknote,
            errorMessage = null,
            onTypeChange = {},
            onNameChange = {},
            onBalanceChange = {},
            onCurrencyChange = {},
            onLast4Change = {},
            onCreditLimitChange = {},
            onColorChange = {},
            onSaveAndContinue = {}
        )
    }
}

@Preview(showBackground = true, name = "Step 5: Profile Customization")
@Composable
fun Step5ProfilePreview() {
    AppVittifyTheme {
        ProfileSetupStep(
            profileState = EditProfileState(editedUserName = "Rushi"),
            onNameChange = {},
            onProfileImageChange = {},
            onBackgroundColorChange = {},
            onSaveProfile = {}
        )
    }
}

@Preview(showBackground = true, name = "Step 6: Partner Sync")
@Composable
fun Step6PartnerSyncPreview() {
    AppVittifyTheme {
        PartnerSyncStep(
            clusterId = "vittify-mint-42",
            pairingCode = "vittify-mint-42",
            myDeviceName = "Alex's Pixel 8",
            qrBitmap = null,
            isGeneratingQr = false,
            isPartnerPaired = false,
            partnerName = null,
            pairingInput = "",
            onPairingInputChange = {},
            onApplyPairingCode = {},
            onScanPartnerQrCamera = {},
            onCopyCode = {},
            onCompleteSetup = {},
            onPairLater = {}
        )
    }
}
