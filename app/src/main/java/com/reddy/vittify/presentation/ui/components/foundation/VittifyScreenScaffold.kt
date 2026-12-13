package com.reddy.vittify.presentation.ui.components.foundation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import com.reddy.vittify.presentation.common.core.UiError
import com.reddy.vittify.presentation.navigation.LocalBottomNavPadding
import com.reddy.vittify.presentation.ui.components.feedback.VittifyLoadingIndicator
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme

/**
 * Single screen scaffold unifying top app bar, pull-to-refresh, bottom nav clearance,
 * loading/empty/error states, and responsive tablet/foldable max-width centering.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VittifyScreenScaffold(
    modifier: Modifier = Modifier,
    topBar: (@Composable () -> Unit)? = null,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    floatingActionButton: (@Composable () -> Unit)? = null,
    snackbarHost: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    containerColor: Color = MaterialTheme.colorScheme.background,
    bottomPadding: Dp = LocalBottomNavPadding.current,
    isLoading: Boolean = false,
    isEmpty: Boolean = false,
    error: UiError? = null,
    onRetry: (() -> Unit)? = null,
    retryLabel: String = "Try again",
    isRefreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    constrainMaxWidth: Boolean = true,
    loadingContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VittifyLoadingIndicator()
        }
    },
    emptyContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            VittifyStateView(
                title = "Nothing here yet",
                message = "Items will show up here as you use Vittify."
            )
        }
    },
    content: @Composable BoxScope.(innerPadding: PaddingValues) -> Unit
) {
    val sizes = VittifyTheme.sizes
    val spacing = VittifyTheme.spacing
    val resolvedContainerColor = if (VittifyTheme.current.isPlayfulBackground) {
        Color.Transparent
    } else {
        containerColor
    }

    val scrollModifier = if (scrollBehavior != null) {
        Modifier.nestedScroll(scrollBehavior.nestedScrollConnection)
    } else {
        Modifier
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .then(scrollModifier),
        topBar = { topBar?.invoke() },
        snackbarHost = {
            if (floatingActionButton != null) {
                // Material3 Scaffold already stacks snackbarHost above the FAB,
                // which already carries bottomPadding clearance.
                snackbarHost()
            } else {
                Box(modifier = Modifier.padding(bottom = bottomPadding)) {
                    snackbarHost()
                }
            }
        },
        bottomBar = bottomBar,
        floatingActionButton = {
            if (floatingActionButton != null) {
                Box(modifier = Modifier.padding(bottom = bottomPadding)) {
                    floatingActionButton()
                }
            }
        },
        containerColor = resolvedContainerColor
    ) { scaffoldPadding ->
        val mergedPadding = PaddingValues(
            top = scaffoldPadding.calculateTopPadding(),
            bottom = scaffoldPadding.calculateBottomPadding() + bottomPadding
        )

        val bodyHost: @Composable () -> Unit = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                val widthModifier = if (constrainMaxWidth && VittifyTheme.windowWidthClass.isMediumOrLarger) {
                    Modifier.widthIn(max = sizes.maxContentWidth).fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth()
                }

                Box(
                    modifier = widthModifier.fillMaxSize()
                ) {
                    when {
                        isLoading -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(mergedPadding)
                                    .padding(horizontal = spacing.standard)
                            ) {
                                loadingContent()
                            }
                        }
                        error != null -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(mergedPadding),
                                contentAlignment = Alignment.Center
                            ) {
                                VittifyStateView(
                                    mode = VittifyStateMode.Error,
                                    title = error.title.asString(),
                                    message = error.message.asString(),
                                    actionLabel = if (error.isRetryable && onRetry != null) retryLabel else null,
                                    onAction = onRetry
                                )
                            }
                        }
                        isEmpty -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(mergedPadding),
                                contentAlignment = Alignment.Center
                            ) {
                                emptyContent()
                            }
                        }
                        else -> content(mergedPadding)
                    }
                }
            }
        }

        if (onRefresh != null) {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize()
            ) {
                bodyHost()
            }
        } else {
            bodyHost()
        }
    }
}
