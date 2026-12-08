package com.reddy.vittify.presentation.ui.features.settings.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.BuildConfig
import com.reddy.vittify.R
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.features.settings.SettingsViewModel
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyBadgeTone
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

data class Library(
    val name: String,
    val licenseCount: Int,
    val licenseText: String
)

private fun apacheLicense20(copyrightLine: String = "Copyright [yyyy] [name of copyright owner]"): String = """
    |Apache License 2.0
    |$copyrightLine
    |
    |   Licensed under the Apache License, Version 2.0 (the "License");
    |   you may not use this file except in compliance with the License.
    |   You may obtain a copy of the License at
    |
    |       http://www.apache.org/licenses/LICENSE-2.0
    |
    |   Unless required by applicable law or agreed to in writing, software
    |   distributed under the License is distributed on an "AS IS" BASIS,
    |   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    |   See the License for the specific language governing permissions and
    |   limitations under the License.
""".trimMargin()

private val PDFBOX_LICENSE = apacheLicense20() + "\n\n" + """
    |EXTERNAL COMPONENTS
    |
    |Contributions made to the original PDFBox and FontBox projects:
    |Copyright (c) 2002-2007, www.pdfbox.org. All rights reserved. (BSD 3-Clause)
    |Adobe Font Metrics (AFM) for PDF Core 14 Fonts — Adobe Systems Incorporated.
    |CMaps for PDF Fonts — Copyright 1990-2009 Adobe Systems Incorporated. All rights reserved.
    |PaDaF PDF/A preflight — Copyright 2010 Atos Worldline SAS (Apache License 2.0).
""".trimMargin()

private val WEBRTC_LICENSE = """
    |BSD 3-Clause License
    |Copyright (c) 2011, The WebRTC project authors. All rights reserved.
    |Copyright (c) 2022-2025, Stream.io Inc. All rights reserved.
    |
    |Redistribution and use in source and binary forms, with or without modification, are permitted provided that the following conditions are met:
    |
    |1. Redistributions of source code must retain the above copyright notice, this list of conditions and the following disclaimer.
    |2. Redistributions in binary form must reproduce the above copyright notice, this list of conditions and the following disclaimer in the documentation and/or other materials provided with the distribution.
    |3. Neither the name of the copyright holder nor the names of its contributors may be used to endorse or promote products derived from this software without specific prior written permission.
    |
    |THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS" AND ANY EXPRESS OR IMPLIED WARRANTIES ARE DISCLAIMED.
""".trimMargin()

@Composable
fun LicensesScreen(
    onNavigateBack: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val spacing = VittifyTheme.spacing
    val databaseVersion by settingsViewModel.databaseVersion.collectAsStateWithLifecycle()
    var selectedLibrary by remember { mutableStateOf<Library?>(null) }

    val libraries = remember {
        listOf(
            Library("Jetpack Compose", 1, apacheLicense20()),
            Library("Hilt", 1, apacheLicense20()),
            Library("Room Database", 1, apacheLicense20()),
            Library("Haze", 1, apacheLicense20()),
            Library("Ktor", 1, apacheLicense20()),
            Library("Coil", 1, apacheLicense20()),
            Library("Kotlinx Serialization", 1, apacheLicense20()),
            Library("DataStore", 1, apacheLicense20()),
            Library("Biometric Auth", 1, apacheLicense20()),
            Library("WorkManager", 1, apacheLicense20()),
            Library("Compose Charts", 1, apacheLicense20()),
            Library("Reorderable", 1, apacheLicense20()),
            Library("PDFBox Android", 1, PDFBOX_LICENSE),
            Library("OpenCSV", 1, apacheLicense20()),
            Library("Markdown Support", 1, apacheLicense20("Copyright 2014 FriendCode Inc.")),
            Library("Cashiro", 1, apacheLicense20("Copyright (c) 2024-2025 modestcat / Ritesh Kanwar")),
            Library("ColorPicker Compose", 1, apacheLicense20("Copyright 2020-2025 Jaewoong Eum (skydoves)")),
            Library("Stream WebRTC Android", 1, WEBRTC_LICENSE),
            Library("ZXing", 1, apacheLicense20("Copyright (C) 2008-2025 ZXing authors"))
        )
    }

    AboutScaffold(
        title = selectedLibrary?.name ?: stringResource(R.string.licenses),
        onNavigateBack = {
            if (selectedLibrary != null) {
                selectedLibrary = null
            } else {
                onNavigateBack()
            }
        }
    ) {
        val chosen = selectedLibrary
        if (chosen != null) {
            item(key = "selected_license") {
                VittifyPlatter {
                    Text(
                        text = chosen.licenseText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            item(key = "license_intro") {
                VittifyPlatter {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = spacing.tight),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(spacing.compact)
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.license_version_format, BuildConfig.VERSION_NAME, databaseVersion),
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.license_disclaimer_software),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.license_disclaimer_rates),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.powered_by),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            itemsIndexed(
                items = libraries,
                key = { _, lib -> lib.name }
            ) { index, library ->
                VittifyListItem(
                    position = ListItemPosition.from(index, libraries.size),
                    onClick = { selectedLibrary = library },
                    leading = {
                        VittifyCategoryBadge(
                            iconSpec = VittifyIconSpec.Vector(Icons.Rounded.Gavel),
                            tone = VittifyBadgeTone.ORANGE
                        )
                    },
                    headline = {
                        Text(
                            text = library.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                    },
                    supporting = {
                        Text(
                            text = pluralStringResource(R.plurals.licenses_count, library.licenseCount, library.licenseCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    trailing = {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                )
            }
        }
    }
}
