package com.reddy.vittify.presentation.ui.features.categories

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.features.tags.TagsScreen
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import kotlinx.collections.immutable.persistentListOf

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriesAndTagsScreen(
    onNavigateBack: () -> Unit,
    onTagClick: (TagEntity) -> Unit = {},
    initialMainTab: Int = 0,
    initialTagType: TagType = TagType.PERSON,
    initialPersonId: Long? = null
) {
    val spacing = VittifyTheme.spacing
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val resolvedInitial = remember(initialMainTab, initialTagType) {
        when {
            initialMainTab == 0 -> 0
            initialTagType == TagType.TAG -> 2
            else -> initialMainTab.coerceIn(0, 2)
        }
    }

    var selectedTab by rememberSaveable(resolvedInitial) {
        mutableIntStateOf(resolvedInitial)
    }

    val tabOptions = remember {
        persistentListOf(
            VittifySwitcherOption(value = 0, label = "Categories", icon = Icons.Rounded.Category),
            VittifySwitcherOption(value = 1, label = "People", icon = Icons.Rounded.Person),
            VittifySwitcherOption(value = 2, label = "Tags", icon = Icons.Rounded.LocalOffer)
        )
    }

    VittifyScreenScaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            VittifyTopAppBar(
                mode = VittifyTopBarMode.Standard(
                    title = "Categories & Tags",
                    showBackButton = true,
                    onBackClick = onNavigateBack
                ),
                scrollBehavior = scrollBehavior
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = spacing.standard, vertical = spacing.tight)
            ) {
                VittifySegmentedSwitcher(
                    options = tabOptions,
                    selected = selectedTab,
                    onSelect = { selectedTab = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
            ) {
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "categories_tags_tabs"
                ) { tab ->
                    when (tab) {
                        0 -> CategoriesScreen(
                            onNavigateBack = onNavigateBack,
                            showTopBar = false
                        )
                        1 -> TagsScreen(
                            onNavigateBack = onNavigateBack,
                            onTagClick = onTagClick,
                            initialTab = TagType.PERSON,
                            initialPersonId = initialPersonId,
                            showTopBar = false
                        )
                        else -> TagsScreen(
                            onNavigateBack = onNavigateBack,
                            onTagClick = onTagClick,
                            initialTab = TagType.TAG,
                            initialPersonId = initialPersonId,
                            showTopBar = false
                        )
                    }
                }
            }
        }
    }
}
