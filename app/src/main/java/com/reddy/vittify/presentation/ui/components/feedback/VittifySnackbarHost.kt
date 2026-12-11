package com.reddy.vittify.presentation.ui.components.feedback

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Tokenized [SnackbarHost] wrapper applying Vittify squircle input shape and tonal container roles.
 * Intended for interactive undo/update snackbars where [SnackbarHostState] is required.
 */
@Composable
fun VittifySnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    val shapes = VittifyTheme.shapes

    SnackbarHost(
        hostState = hostState,
        modifier = modifier,
        snackbar = { data ->
            Snackbar(
                snackbarData = data,
                shape = shapes.input,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                actionColor = MaterialTheme.colorScheme.primary,
                actionContentColor = MaterialTheme.colorScheme.primary,
                dismissActionContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    )
}
