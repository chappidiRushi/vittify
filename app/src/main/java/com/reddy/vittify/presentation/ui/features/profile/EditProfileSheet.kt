package com.reddy.vittify.presentation.ui.features.profile

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyProfileAvatar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyClickable
import com.reddy.vittify.utils.AvatarUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditProfileSheet(
    editState: EditProfileState,
    onNameChange: (String) -> Unit,
    onImageChange: (Uri?) -> Unit,
    onBackgroundColorChange: (Color) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit,
    title: String = stringResource(R.string.edit_profile),
    namePlaceholder: String = stringResource(R.string.profile_default_user),
    previewSubtitle: String = stringResource(R.string.profile_preview_subtitle),
    saveButtonText: String = stringResource(R.string.save),
    errorMessage: String? = null,
    allowEmptyAvatar: Boolean = false
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val haptic = rememberAppHapticFeedback()
    val scrollState = rememberScrollState()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val singlePhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImageChange(uri)
        }
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = spacing.standard)
                .padding(bottom = spacing.hero),
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            // Live identity preview platter
            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.hero,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(spacing.standard)
                ) {
                    if (allowEmptyAvatar && editState.editedProfileImageUri == null) {
                        val fallbackBg = if (editState.editedProfileBackgroundColor != Color.Transparent) {
                            editState.editedProfileBackgroundColor
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        Box(
                            modifier = Modifier
                                .size(sizes.avatarLg)
                                .clip(shapes.hero)
                                .background(fallbackBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = title,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(sizes.iconXl)
                            )
                        }
                    } else {
                        VittifyProfileAvatar(
                            profileImageUri = editState.editedProfileImageUri,
                            backgroundColor = editState.editedProfileBackgroundColor,
                            size = sizes.avatarLg,
                            shape = shapes.hero,
                            contentDescription = title
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.micro)) {
                        Text(
                            text = editState.editedUserName.ifBlank { namePlaceholder },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = previewSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            VittifyTextField(
                value = editState.editedUserName,
                onValueChange = onNameChange,
                label = stringResource(R.string.name_label),
                placeholder = namePlaceholder,
                leadingIcon = Icons.Rounded.PersonOutline,
                isRequired = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                Text(
                    text = stringResource(R.string.profile_choose_avatar),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                PresetAvatarSelection(
                    selectedUri = editState.editedProfileImageUri,
                    onSelect = onImageChange
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                VittifyButton(
                    text = stringResource(R.string.gallery),
                    variant = VittifyButtonVariant.Tonal,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.PhotoLibrary,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        singlePhotoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                )

                VittifyButton(
                    text = stringResource(R.string.clear),
                    variant = VittifyButtonVariant.Outlined,
                    size = VittifyButtonSize.Medium,
                    leadingIcon = Icons.Rounded.DeleteOutline,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        onImageChange(null)
                        onBackgroundColorChange(Color.Transparent)
                    }
                )
            }

            VittifyColorPicker(
                initialColor = editState.editedProfileBackgroundColor.toArgb(),
                onColorChanged = { colorInt ->
                    onBackgroundColorChange(Color(colorInt))
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(spacing.tight))

            VittifyButton(
                text = saveButtonText,
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = if (editState.editedUserName.isNotBlank()) {
                    VittifyButtonState.Default
                } else {
                    VittifyButtonState.Disabled
                },
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    haptic.success()
                    onSave()
                }
            )
        }
    }
}

@Composable
fun PresetAvatarSelection(
    selectedUri: Uri?,
    onSelect: (Uri) -> Unit,
    leadingItem: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val motion = VittifyTheme.motion
    val isInspectionMode = LocalInspectionMode.current
    val avatarBoxSize = sizes.fabSize
    val targetPx = with(LocalDensity.current) { avatarBoxSize.roundToPx().coerceAtLeast(1) }

    val resolvedSelectedRes = remember(selectedUri, context) {
        AvatarUtils.resolvePresetAvatarRes(context, selectedUri)
    }

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(spacing.compact),
        contentPadding = PaddingValues(vertical = spacing.micro)
    ) {
        if (leadingItem != null) {
            item(key = "__leading_avatar_action__") {
                leadingItem()
            }
        }
        items(AvatarUtils.PRESET_AVATARS, key = { it }) { avatarRes ->
            val isSelected = resolvedSelectedRes == avatarRes
            val borderColor = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.surfaceContainerHighest
            }
            val borderWidth = if (isSelected) sizes.borderSelected else sizes.borderThin

            Box(
                modifier = Modifier
                    .size(avatarBoxSize)
                    .clip(shapes.pill)
                    .border(width = borderWidth, color = borderColor, shape = shapes.pill)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .vittifyClickable(
                        pressedScale = motion.iconPressScale,
                        hapticSelection = true,
                        role = Role.Button,
                        onClick = { onSelect(AvatarUtils.getAvatarUri(context, avatarRes)) }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (isInspectionMode) {
                    Image(
                        painter = painterResource(id = avatarRes),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    val request = remember(context, avatarRes, targetPx) {
                        ImageRequest.Builder(context)
                            .data(avatarRes)
                            .size(targetPx)
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = request,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
