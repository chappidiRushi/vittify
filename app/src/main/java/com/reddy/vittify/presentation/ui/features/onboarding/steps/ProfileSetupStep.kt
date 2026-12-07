package com.reddy.vittify.presentation.ui.features.onboarding.steps

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.ColorPickerContent
import com.reddy.vittify.presentation.ui.components.ProfileAvatarImage
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.features.profile.EditProfileState
import com.reddy.vittify.presentation.ui.features.profile.PresetAvatarSelection
import com.reddy.vittify.presentation.ui.icons.CloseCircle
import com.reddy.vittify.presentation.ui.icons.Edit2
import com.reddy.vittify.presentation.ui.icons.GalleryExport
import com.reddy.vittify.presentation.ui.icons.Iconax
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Step 5: Profile Customization.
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
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) onProfileImageChange(uri)
    }

    val avatarBgColor = if (profileState.editedProfileBackgroundColor != Color.Transparent) {
        profileState.editedProfileBackgroundColor
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }

    OnboardingStepLayout(
        title = stringResource(R.string.profile_setup_title),
        subtitle = stringResource(R.string.profile_setup_subtitle),
        modifier = modifier,
        footer = {
            VittifyButton(
                text = stringResource(R.string.save_profile_continue),
                onClick = onSaveProfile,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = if (profileState.editedUserName.isNotBlank()) {
                    VittifyButtonState.Default
                } else {
                    VittifyButtonState.Disabled
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        // 1. Live Profile Preview Platter
        VittifyPlatter(shape = shapes.hero) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(spacing.tight)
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
                            ProfileAvatarImage(
                                profileImageUri = profileState.editedProfileImageUri,
                                contentDescription = stringResource(R.string.profile_picture),
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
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

                Text(
                    text = profileState.editedUserName.ifBlank { "Vittify Explorer" },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Text(
                    text = stringResource(R.string.vittify_profile_preview_tag),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // 2. Name Input
        VittifyTextField(
            value = profileState.editedUserName,
            onValueChange = onNameChange,
            label = stringResource(R.string.what_should_we_call_you),
            placeholder = stringResource(R.string.what_should_we_call_you),
            leadingIcon = Iconax.Edit2
        )

        // 3. Preset Avatars & Gallery Picker
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.compact)) {
                Text(
                    text = stringResource(R.string.choose_avatar),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                PresetAvatarSelection(
                    selectedUri = profileState.editedProfileImageUri,
                    onSelect = onProfileImageChange
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    VittifyButton(
                        text = stringResource(R.string.gallery),
                        onClick = { galleryLauncher.launch("image/*") },
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Compact,
                        leadingIcon = Iconax.GalleryExport,
                        modifier = Modifier.weight(1f)
                    )
                    VittifyButton(
                        text = stringResource(R.string.clear),
                        onClick = { onProfileImageChange(null) },
                        variant = VittifyButtonVariant.Tonal,
                        size = VittifyButtonSize.Compact,
                        leadingIcon = Iconax.CloseCircle,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // 4. Avatar Background Color Palette
        VittifyPlatter {
            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = stringResource(R.string.profile_color),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                ColorPickerContent(
                    initialColor = profileState.editedProfileBackgroundColor.toArgb(),
                    onColorChanged = { onBackgroundColorChange(Color(it)) }
                )
            }
        }
    }
}
