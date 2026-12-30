package com.reddy.vittify.presentation.ui.features.onboarding.steps

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyExpressiveHeadline
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTextEffect
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.features.profile.EditProfileState
import com.reddy.vittify.presentation.ui.features.profile.PresetAvatarSelection
import com.reddy.vittify.presentation.ui.icons.Edit2
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyClickable
import com.reddy.vittify.utils.AvatarUtils

/**
 * Step 5: Profile Customization with horizontal identity preview, inline gallery avatar slot, and tint picker.
 */
@Composable
fun ProfileSetupStep(
    profileState: EditProfileState,
    onNameChange: (String) -> Unit,
    onProfileImageChange: (Uri?) -> Unit,
    onBackgroundColorChange: (Color) -> Unit,
    onSaveProfile: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val alpha = VittifyTheme.alpha

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onProfileImageChange(uri)
    }

    val targetAvatarBg = if (profileState.editedProfileBackgroundColor != Color.Transparent) {
        profileState.editedProfileBackgroundColor
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    val avatarBgColor by animateColorAsState(
        targetValue = targetAvatarBg,
        animationSpec = motion.snappyColorSpec,
        label = "profile_avatar_bg"
    )

    val isCustomPhoto = remember(profileState.editedProfileImageUri, context) {
        profileState.editedProfileImageUri != null &&
            AvatarUtils.resolvePresetAvatarRes(context, profileState.editedProfileImageUri) == null
    }
    val isCustomized = profileState.editedProfileImageUri != null ||
        (profileState.editedProfileBackgroundColor != Color.Transparent &&
            profileState.editedProfileBackgroundColor.toArgb() != 0)

    val headlineText = stringResource(R.string.profile_setup_headline)
    val headlineAccent = stringResource(R.string.profile_setup_headline_accent)

    OnboardingStepLayout(
        title = headlineText,
        subtitle = stringResource(R.string.profile_setup_subtitle),
        modifier = modifier,
        titleContent = {
            VittifyExpressiveHeadline(
                text = headlineText,
                accentText = headlineAccent,
                effect = VittifyTextEffect.WordRise,
                replayKey = "profile_headline"
            )
        },
        footer = {
            VittifyButton(
                text = stringResource(R.string.save_profile_continue),
                onClick = onSaveProfile,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                state = if (profileState.editedUserName.isNotBlank()) {
                    VittifyButtonState.Default
                } else {
                    VittifyButtonState.Disabled
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        // 1. Compact Horizontal Identity Preview Platter
        VittifyPlatter(shape = shapes.hero) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.standard)
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.avatarLg)
                        .vittifyClickable(
                            pressedScale = motion.iconPressScale,
                            showIndication = false,
                            role = Role.Button,
                            onClickLabel = stringResource(R.string.gallery),
                            onClick = { galleryLauncher.launch("image/*") }
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizes.avatarLg)
                            .clip(shapes.pill)
                            .background(avatarBgColor),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(sizes.avatarInnerLg)
                                .clip(shapes.pill),
                            contentAlignment = Alignment.Center
                        ) {
                            if (profileState.editedProfileImageUri != null) {
                                VittifyProfileAvatar(
                                    profileImageUri = profileState.editedProfileImageUri,
                                    contentDescription = stringResource(R.string.profile_picture),
                                    size = sizes.avatarInnerLg,
                                    shape = shapes.pill,
                                    defaultAvatarRes = R.drawable.vittify
                                )
                            } else {
                                Image(
                                    painter = painterResource(id = R.drawable.vittify),
                                    contentDescription = stringResource(R.string.app_logo),
                                    modifier = Modifier.size(sizes.settingsBadge),
                                    contentScale = ContentScale.Fit
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(sizes.iconLg)
                            .clip(shapes.pill)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(
                                width = sizes.borderSelected,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                shape = shapes.pill
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(sizes.iconXxs)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(spacing.micro)
                ) {
                    Text(
                        text = profileState.editedUserName.ifBlank {
                            stringResource(R.string.profile_name_preview_placeholder)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = stringResource(R.string.profile_preview_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                AnimatedVisibility(
                    visible = isCustomized,
                    enter = fadeIn(motion.quickTweenFloatSpec),
                    exit = fadeOut(motion.quickTweenFloatSpec)
                ) {
                    VittifyChip(
                        label = stringResource(R.string.reset),
                        variant = VittifyChipVariant.Action,
                        compact = true,
                        onClick = {
                            onProfileImageChange(null)
                            onBackgroundColorChange(Color.Transparent)
                        }
                    )
                }
            }
        }

        // 2. Unified Setup Platter: Name, Avatar Strip (with Gallery slot), & Badge Tint
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                VittifyTextField(
                    value = profileState.editedUserName,
                    onValueChange = onNameChange,
                    label = stringResource(R.string.what_should_we_call_you),
                    placeholder = stringResource(R.string.what_should_we_call_you),
                    leadingIcon = Iconax.Edit2,
                    isRequired = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done
                    )
                )

                HorizontalDivider(color = VittifyTheme.dividerColor())

                Text(
                    text = stringResource(R.string.choose_avatar),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PresetAvatarSelection(
                    selectedUri = profileState.editedProfileImageUri,
                    onSelect = onProfileImageChange,
                    leadingItem = {
                        val slotBorderColor = if (isCustomPhoto) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = alpha.focusedBorder)
                        }
                        val slotContainerColor = if (isCustomPhoto) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                        Box(
                            modifier = Modifier
                                .size(sizes.fabSize)
                                .clip(shapes.pill)
                                .border(
                                    width = if (isCustomPhoto) sizes.borderSelected else sizes.borderThin,
                                    color = slotBorderColor,
                                    shape = shapes.pill
                                )
                                .background(slotContainerColor)
                                .vittifyClickable(
                                    pressedScale = motion.iconPressScale,
                                    hapticSelection = true,
                                    role = Role.Button,
                                    onClickLabel = stringResource(R.string.gallery),
                                    onClick = { galleryLauncher.launch("image/*") }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = stringResource(R.string.gallery),
                                tint = if (isCustomPhoto) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(sizes.iconMd)
                            )
                        }
                    }
                )

                HorizontalDivider(color = VittifyTheme.dividerColor())

                VittifyColorPicker(
                    initialColor = profileState.editedProfileBackgroundColor.toArgb(),
                    onColorChanged = { onBackgroundColorChange(Color(it)) },
                    title = stringResource(R.string.profile_color)
                )
            }
        }
    }
}
