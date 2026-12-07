package com.reddy.vittify.presentation.ui.components.financial

import android.content.Context
import android.net.Uri
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.reddy.vittify.presentation.common.icons.BrandIcons
import com.reddy.vittify.presentation.common.icons.IconResource
import com.reddy.vittify.presentation.ui.components.VittifySvgShape
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.utils.IconResolutionUtils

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
        val preserveOriginalTint: Boolean = true,
        val fillContainer: Boolean = false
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
    val context = LocalContext.current
    val targetPx = with(LocalDensity.current) { badgeSize.roundToPx().coerceAtLeast(1) }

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
            is VittifyIconSpec.Drawable -> if (iconSpec.fillContainer) {
                val request = remember(context, iconSpec.resId, targetPx) {
                    ImageRequest.Builder(context)
                        .data(iconSpec.resId)
                        .size(targetPx, targetPx)
                        .crossfade(false)
                        .build()
                }
                AsyncImage(
                    model = request,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    painter = painterResource(id = iconSpec.resId),
                    contentDescription = contentDescription,
                    tint = if (iconSpec.preserveOriginalTint) Color.Unspecified else contentColor,
                    modifier = Modifier
                        .size(iconSize)
                        .padding(spacing.none)
                )
            }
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

/**
 * Converts a resolved [IconResource] into [VittifyIconSpec], preserving multi-color
 * artwork on brand logos and 3D category illustrations while letting full brand marks fill the badge.
 */
fun IconResource.toVittifyIconSpec(): VittifyIconSpec = when (this) {
    is IconResource.DrawableResource -> VittifyIconSpec.Drawable(
        resId = resId,
        preserveOriginalTint = true,
        fillContainer = true
    )
    is IconResource.TintedResIcon -> VittifyIconSpec.Drawable(
        resId = resId,
        preserveOriginalTint = true,
        fillContainer = false
    )
    is IconResource.VectorIcon -> VittifyIconSpec.Vector(
        imageVector = icon,
        preserveOriginalTint = false
    )
}

/**
 * Resolves the display [VittifyIconSpec] for a bank/card/wallet account, prioritizing matched
 * brand logos before custom account icons and vector fallbacks.
 */
fun resolveAccountIconSpec(
    context: Context,
    bankName: String,
    accountName: String? = null,
    iconResId: Int = 0,
    iconName: String? = null,
    isCreditCard: Boolean = false
): VittifyIconSpec {
    val brandLogoResId = BrandIcons.getIconResource(bankName)
        ?: accountName?.takeIf { it.isNotBlank() }?.let { BrandIcons.getIconResource(it) }
    if (brandLogoResId != null) {
        return VittifyIconSpec.Drawable(
            resId = brandLogoResId,
            preserveOriginalTint = true,
            fillContainer = true
        )
    }

    val customResId = when {
        !iconName.isNullOrBlank() -> IconResolutionUtils.nameToResId(context, iconName)
        iconResId != 0 -> IconResolutionUtils.getSafeResId(context, iconResId, 0)
        else -> 0
    }
    if (customResId != 0) {
        val isBrandDrawable = !iconName.isNullOrBlank() && (
            iconName.startsWith("ic_brand") ||
                iconName.startsWith("ic_launcher") ||
                iconName.startsWith("merchant_")
            )
        return VittifyIconSpec.Drawable(
            resId = customResId,
            preserveOriginalTint = true,
            fillContainer = isBrandDrawable
        )
    }

    return VittifyIconSpec.Vector(
        if (isCreditCard) Icons.Rounded.CreditCard else Icons.Rounded.AccountBalance
    )
}

/**
 * Resolves the display [VittifyIconSpec] for a category or subcategory entity, falling back to
 * [fallbackVector] when no valid drawable resource is configured.
 */
fun resolveCategoryIconSpec(
    context: Context,
    iconName: String?,
    iconResId: Int,
    fallbackVector: ImageVector
): VittifyIconSpec {
    val resolvedResId = when {
        !iconName.isNullOrBlank() -> {
            val res = IconResolutionUtils.nameToResId(context, iconName)
            if (res != 0) res else IconResolutionUtils.getSafeResId(context, iconResId, 0)
        }
        iconResId != 0 -> IconResolutionUtils.getSafeResId(context, iconResId, 0)
        else -> 0
    }
    return if (resolvedResId != 0) {
        VittifyIconSpec.Drawable(resId = resolvedResId, preserveOriginalTint = true)
    } else {
        VittifyIconSpec.Vector(imageVector = fallbackVector)
    }
}
