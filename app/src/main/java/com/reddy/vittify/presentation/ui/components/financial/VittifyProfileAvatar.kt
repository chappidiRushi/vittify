package com.reddy.vittify.presentation.ui.components.financial

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.rememberAppHapticFeedback
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.theme.vittifyPressScale
import com.reddy.vittify.utils.AvatarUtils

/**
 * Tokenized user avatar component replacing legacy ProfileAvatar / ProfileAvatarImage wrappers.
 * Resolves preset avatar resources synchronously or falls back cleanly for custom URIs.
 */
@Composable
fun VittifyProfileAvatar(
    profileImageUri: Uri?,
    modifier: Modifier = Modifier,
    backgroundColor: Color = Color.Transparent,
    size: Dp = VittifyTheme.sizes.avatarMd,
    shape: Shape = VittifyTheme.shapes.pill,
    contentDescription: String = stringResource(R.string.profile_desc),
    @DrawableRes defaultAvatarRes: Int = R.drawable.avatar_1,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val isInspectionMode = LocalInspectionMode.current
    val targetPx = with(LocalDensity.current) { size.roundToPx().coerceAtLeast(1) }
    val motion = VittifyTheme.motion
    val haptic = rememberAppHapticFeedback()
    val interactionSource = remember { MutableInteractionSource() }

    val presetRes = remember(profileImageUri, context) {
        AvatarUtils.resolvePresetAvatarRes(context, profileImageUri)
    }
    val hasCustomUri = remember(profileImageUri) {
        val raw = profileImageUri?.toString()?.trim().orEmpty()
        raw.isNotEmpty() && raw != "null"
    }

    val clickModifier = if (onClick != null) {
        Modifier
            .vittifyPressScale(
                interactionSource = interactionSource,
                pressedScale = motion.iconPressScale,
                reducedMotion = motion.reducedMotion
            )
            .semantics { role = Role.Button }
            .clickable(interactionSource = interactionSource, indication = null) {
                haptic.click()
                onClick()
            }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .background(backgroundColor)
            .then(clickModifier),
        contentAlignment = Alignment.Center
    ) {
        val drawableRes = presetRes ?: if (!hasCustomUri) defaultAvatarRes else null
        when {
            drawableRes != null && isInspectionMode -> {
                Image(
                    painter = painterResource(id = drawableRes),
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            drawableRes != null -> {
                val request = remember(context, drawableRes, targetPx) {
                    ImageRequest.Builder(context)
                        .data(drawableRes)
                        .size(targetPx)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
            else -> {
                val request = remember(context, profileImageUri, targetPx) {
                    ImageRequest.Builder(context)
                        .data(profileImageUri)
                        .size(targetPx)
                        .crossfade(true)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = defaultAvatarRes),
                    fallback = painterResource(id = defaultAvatarRes)
                )
            }
        }
    }
}
