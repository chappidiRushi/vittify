package com.reddy.vittify.presentation.ui.components.financial

import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import com.reddy.vittify.presentation.ui.components.VittifySvgShape
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

@Immutable
enum class VittifyBadgeShape {
    Squircle,
    Circle,
    Clover,
    Flower,
    Scallop,
    Pentagon,
    TiltedOval
}

@Immutable
sealed interface VittifyIconSpec {
    @Immutable
    data class Vector(
        val imageVector: ImageVector,
        val preserveOriginalTint: Boolean = false
    ) : VittifyIconSpec

    @Immutable
    data class Drawable(
        @DrawableRes val resId: Int,
        val preserveOriginalTint: Boolean = true
    ) : VittifyIconSpec

    @Immutable
    data class RemoteUri(
        val uri: Uri,
        @DrawableRes val fallbackResId: Int
    ) : VittifyIconSpec

    @Immutable
    data class Monogram(val text: String) : VittifyIconSpec
}

@Composable
fun VittifyBadgeShape.toComposeShape(): Shape {
    val shapes = VittifyTheme.shapes
    return when (this) {
        VittifyBadgeShape.Squircle -> shapes.badge
        VittifyBadgeShape.Circle -> shapes.pill
        VittifyBadgeShape.Clover -> VittifySvgShape.CLOVER_4.composeShape
        VittifyBadgeShape.Flower -> VittifySvgShape.STAR_8.composeShape
        VittifyBadgeShape.Scallop -> VittifySvgShape.SCALLOP_12.composeShape
        VittifyBadgeShape.Pentagon -> VittifySvgShape.PENTAGON.composeShape
        VittifyBadgeShape.TiltedOval -> VittifySvgShape.TILTED_OVAL.composeShape
    }
}

/**
 * Unified category/settings/brand badge replacing CategoryChip, BrandIcon, and SettingsShapeIconBadge.
 */
@Composable
fun VittifyCategoryBadge(
    iconSpec: VittifyIconSpec,
    modifier: Modifier = Modifier,
    tone: VittifyBadgeTone = VittifyBadgeTone.NEUTRAL,
    badgeShape: VittifyBadgeShape = VittifyBadgeShape.Squircle,
    badgeSize: Dp = VittifyTheme.sizes.categoryBadge,
    iconSize: Dp = VittifyTheme.sizes.iconLg,
    containerColorOverride: Color? = null,
    contentColorOverride: Color? = null,
    contentDescription: String? = null
) {
    val tonalPair = VittifyTheme.colors.badgePair(tone)
    val containerColor = containerColorOverride ?: tonalPair.container
    val contentColor = contentColorOverride ?: tonalPair.content
    val resolvedShape = badgeShape.toComposeShape()
    val spacing = VittifyTheme.spacing

    Box(
        modifier = modifier
            .size(badgeSize)
            .clip(resolvedShape)
            .background(containerColor, resolvedShape),
        contentAlignment = Alignment.Center
    ) {
        when (iconSpec) {
            is VittifyIconSpec.Vector -> Icon(
                imageVector = iconSpec.imageVector,
                contentDescription = contentDescription,
                tint = if (iconSpec.preserveOriginalTint) Color.Unspecified else contentColor,
                modifier = Modifier.size(iconSize)
            )
            is VittifyIconSpec.Drawable -> Icon(
                painter = painterResource(id = iconSpec.resId),
                contentDescription = contentDescription,
                tint = if (iconSpec.preserveOriginalTint) Color.Unspecified else contentColor,
                modifier = Modifier
                    .size(iconSize)
                    .padding(spacing.none)
            )
            is VittifyIconSpec.RemoteUri -> AsyncImage(
                model = iconSpec.uri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(id = iconSpec.fallbackResId),
                error = painterResource(id = iconSpec.fallbackResId),
                modifier = Modifier.fillMaxSize()
            )
            is VittifyIconSpec.Monogram -> Text(
                text = iconSpec.text.take(2).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

/**
 * Circular avatar for user/partner profile photos or preset drawable avatars.
 */
@Composable
fun VittifyBrandAvatar(
    iconSpec: VittifyIconSpec,
    modifier: Modifier = Modifier,
    size: Dp = VittifyTheme.sizes.avatarSm,
    tone: VittifyBadgeTone = VittifyBadgeTone.BLUE,
    contentDescription: String? = null
) {
    val shapes = VittifyTheme.shapes
    val tonalPair = VittifyTheme.colors.badgePair(tone)

    Box(
        modifier = modifier
            .size(size)
            .clip(shapes.pill)
            .background(tonalPair.container),
        contentAlignment = Alignment.Center
    ) {
        when (iconSpec) {
            is VittifyIconSpec.RemoteUri -> AsyncImage(
                model = iconSpec.uri,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                placeholder = painterResource(id = iconSpec.fallbackResId),
                error = painterResource(id = iconSpec.fallbackResId),
                modifier = Modifier.fillMaxSize()
            )
            is VittifyIconSpec.Drawable -> Image(
                painter = painterResource(id = iconSpec.resId),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            is VittifyIconSpec.Vector -> Icon(
                imageVector = iconSpec.imageVector,
                contentDescription = contentDescription,
                tint = tonalPair.content,
                modifier = Modifier.size(size * 0.55f)
            )
            is VittifyIconSpec.Monogram -> Text(
                text = iconSpec.text.take(2).uppercase(),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = tonalPair.content
            )
        }
    }
}
