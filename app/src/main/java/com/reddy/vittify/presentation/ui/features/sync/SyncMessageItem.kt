package com.reddy.vittify.presentation.ui.features.sync

import androidx.compose.runtime.Immutable
import com.reddy.parser.core.ParsedTransaction

@Immutable
data class SyncMessageItem(
    val id: String,
    val parsedTransaction: ParsedTransaction,
    val sender: String,
    val smsBody: String,
    val timestamp: Long,
    val isSelected: Boolean = true
)
