package com.reddy.vittify.presentation.ui.features.settings.about

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.core.net.toUri
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

data class CreditItem(
    val title: String,
    val author: String,
    val description: String,
    val url: String? = null,
    val tag: String,
    val badgeShape: VittifyBadgeShape = VittifyBadgeShape.Squircle,
    val badgeTone: VittifyBadgeTone = VittifyBadgeTone.BLUE
)

private val CREDITS_LIST = listOf(
    CreditItem(
        title = "Cashiro",
        author = "modestcat / Ritesh Kanwar",
        description = "Vittify was forked from Cashiro. We express our utmost gratitude to modestcat (Ritesh Kanwar) for creating the original open-source application and establishing the initial design patterns and transaction tracking architecture.",
        url = "https://github.com/modestcat03",
        tag = "Original Project",
        badgeShape = VittifyBadgeShape.Flower,
        badgeTone = VittifyBadgeTone.RED
    ),
    CreditItem(
        title = "Jetpack Compose & Material 3 Expressive",
        author = "Google & Android Open Source Project",
        description = "Modern UI toolkit, squircle geometry, spring physics, and Material 3 design foundation.",
        url = "https://developer.android.com/jetpack/compose",
        tag = "Core Framework",
        badgeShape = VittifyBadgeShape.Scallop,
        badgeTone = VittifyBadgeTone.GREEN
    ),
    CreditItem(
        title = "Haze",
        author = "Chris Banes",
        description = "High-performance glassmorphic background blurs and blur effects for Jetpack Compose.",
        url = "https://github.com/chrisbanes/haze",
        tag = "Graphics",
        badgeShape = VittifyBadgeShape.Flower,
        badgeTone = VittifyBadgeTone.PURPLE
    ),
    CreditItem(
        title = "ColorPicker Compose",
        author = "Jaewoong Eum (skydoves)",
        description = "Lightweight HSV and palette color picker for Compose themes and custom account styling.",
        url = "https://github.com/skydoves/colorpicker-compose",
        tag = "UI Component",
        badgeShape = VittifyBadgeShape.Pentagon,
        badgeTone = VittifyBadgeTone.ORANGE
    ),
    CreditItem(
        title = "Stream WebRTC Android",
        author = "Stream.io",
        description = "Robust WebRTC bindings powering encrypted, serverless Peer-to-Peer (P2P) device pairing and Couple Tracker.",
        url = "https://github.com/getstream/webrtc-android",
        tag = "Networking",
        badgeShape = VittifyBadgeShape.TiltedOval,
        badgeTone = VittifyBadgeTone.BLUE
    ),
    CreditItem(
        title = "ZXing ('Zebra Crossing')",
        author = "Sean Owen & ZXing Authors",
        description = "Multi-format 1D/2D barcode image processing and QR code pairing.",
        url = "https://github.com/zxing/zxing",
        tag = "Utilities",
        badgeShape = VittifyBadgeShape.Clover,
        badgeTone = VittifyBadgeTone.CYAN
    ),
    CreditItem(
        title = "PDFBox-Android",
        author = "Tom Roush & Apache Software Foundation",
        description = "Port of Apache PDFBox library enabling local, on-device financial statement PDF report generation.",
        url = "https://github.com/TomRoush/PdfBox-Android",
        tag = "Document Engine",
        badgeShape = VittifyBadgeShape.TiltedOval,
        badgeTone = VittifyBadgeTone.RED
    ),
    CreditItem(
        title = "OpenCSV",
        author = "Sean Connolly & Contributors",
        description = "Fast, clean CSV data export parser allowing seamless financial spreadsheet exports.",
        url = "https://opencsv.sourceforge.net/",
        tag = "Data Export",
        badgeShape = VittifyBadgeShape.Scallop,
        badgeTone = VittifyBadgeTone.GREEN
    ),
    CreditItem(
        title = "Coil 3",
        author = "Coil Contributors",
        description = "Kotlin-first, coroutine-based modern image loading library for Android and Compose.",
        url = "https://github.com/coil-kt/coil",
        tag = "Image Loading",
        badgeShape = VittifyBadgeShape.Flower,
        badgeTone = VittifyBadgeTone.ORANGE
    ),
    CreditItem(
        title = "Kotlin Coroutines, Serialization & Ktor",
        author = "JetBrains",
        description = "First-class asynchronous coroutine flows, type-safe JSON serialization, and lightweight HTTP client engines.",
        url = "https://kotlinlang.org/",
        tag = "Language & Runtime",
        badgeShape = VittifyBadgeShape.Pentagon,
        badgeTone = VittifyBadgeTone.PURPLE
    ),
    CreditItem(
        title = "Iconax & Material Symbols",
        author = "Design Contributors",
        description = "Refined outline and filled vector iconography ensuring optical consistency across the entire UI.",
        url = null,
        tag = "Iconography",
        badgeShape = VittifyBadgeShape.Flower,
        badgeTone = VittifyBadgeTone.CYAN
    )
)

@Composable
fun CreditsScreen(
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing

    AboutScaffold(
        title = stringResource(R.string.credits),
        onNavigateBack = onNavigateBack
    ) {
        item(key = "credits_hero") {
            AboutHeroBanner(
                title = "Standing on the Shoulders of Giants",
                subtitle = "Vittify is created with profound appreciation for the open-source community, whose passionate work makes modern software possible.",
                icon = Icons.Rounded.Favorite,
                badgeTone = VittifyBadgeTone.RED
            )
        }

        items(
            items = CREDITS_LIST,
            key = { it.title }
        ) { item ->
            val isHighlighted = item.title == "Cashiro"
            VittifyPlatter(
                containerColor = if (isHighlighted) {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                } else {
                    VittifyTheme.platterColor()
                }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                            modifier = Modifier.weight(1f)
                        ) {
                            VittifyCategoryBadge(
                                iconSpec = VittifyIconSpec.Vector(
                                    if (isHighlighted) Icons.Rounded.Favorite else Icons.Rounded.Code
                                ),
                                tone = item.badgeTone,
                                badgeShape = item.badgeShape
                            )
                            Column {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = item.author,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        VittifyChip(
                            label = item.tag,
                            variant = VittifyChipVariant.StatusTag,
                            compact = true
                        )
                    }

                    Text(
                        text = item.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    item.url?.let { url ->
                        VittifyButton(
                            text = if (isHighlighted) "View Original Author" else "Learn more",
                            onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) },
                            variant = VittifyButtonVariant.Tonal,
                            size = VittifyButtonSize.Compact,
                            trailingIcon = Icons.AutoMirrored.Rounded.OpenInNew
                        )
                    }
                }
            }
        }

        item(key = "credits_footer") {
            Text(
                text = "Thank you to every developer and designer whose contributions shaped Vittify.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = spacing.compact)
            )
        }
    }
}
