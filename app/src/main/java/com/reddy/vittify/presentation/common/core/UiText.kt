package com.reddy.vittify.presentation.common.core

import android.content.Context
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Context-free text abstraction so ViewModels never hold Android Context or Toast references.
 */
@Immutable
sealed interface UiText {
    @Immutable
    data class Dynamic(val value: String) : UiText

    @Immutable
    data class Resource(
        @StringRes val resId: Int,
        val args: ImmutableList<Any> = persistentListOf()
    ) : UiText

    @Immutable
    data class Plural(
        @PluralsRes val resId: Int,
        val count: Int,
        val args: ImmutableList<Any> = persistentListOf()
    ) : UiText

    @Composable
    fun asString(): String = when (this) {
        is Dynamic -> value
        is Resource -> if (args.isEmpty()) stringResource(resId) else stringResource(resId, *args.toTypedArray())
        is Plural -> if (args.isEmpty()) pluralStringResource(resId, count, count) else pluralStringResource(resId, count, *args.toTypedArray())
    }

    fun asString(context: Context): String = when (this) {
        is Dynamic -> value
        is Resource -> if (args.isEmpty()) context.getString(resId) else context.getString(resId, *args.toTypedArray())
        is Plural -> if (args.isEmpty()) context.resources.getQuantityString(resId, count, count) else context.resources.getQuantityString(resId, count, *args.toTypedArray())
    }

    companion object {
        fun of(text: String): UiText = Dynamic(text)
        fun res(@StringRes id: Int, vararg args: Any): UiText =
            Resource(id, persistentListOf(*args))
    }
}

/**
 * Calm, actionable, human-readable error state model per GEMINI.md Rule 51.
 */
@Immutable
data class UiError(
    val title: UiText,
    val message: UiText,
    val isRetryable: Boolean = true
)
