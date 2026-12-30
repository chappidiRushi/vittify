package com.reddy.vittify.presentation.ui.features.tags

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.graphics.toColorInt
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.reddy.vittify.data.database.entity.LedgerDirection
import com.reddy.vittify.data.database.entity.PersonLedgerEntryEntity
import com.reddy.vittify.data.database.entity.TagEntity
import com.reddy.vittify.data.database.entity.TagType
import com.reddy.vittify.data.repository.TagRepository
import com.reddy.vittify.presentation.common.core.FinancialTone
import com.reddy.vittify.presentation.common.core.MoneyFormatter
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonSize
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonState
import com.reddy.vittify.presentation.ui.components.buttons.VittifyButtonVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChip
import com.reddy.vittify.presentation.ui.components.buttons.VittifyChipVariant
import com.reddy.vittify.presentation.ui.components.buttons.VittifyFab
import com.reddy.vittify.presentation.ui.components.buttons.VittifyIconButton
import com.reddy.vittify.presentation.ui.components.buttons.VittifySegmentedSwitcher
import com.reddy.vittify.presentation.ui.components.buttons.VittifySwitcherOption
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateMode
import com.reddy.vittify.presentation.ui.components.feedback.VittifyStateView
import com.reddy.vittify.presentation.ui.components.financial.VittifyBadgeShape
import com.reddy.vittify.presentation.ui.components.financial.VittifyCategoryBadge
import com.reddy.vittify.presentation.ui.components.financial.VittifyIconSpec
import com.reddy.vittify.presentation.ui.components.financial.VittifyListItem
import com.reddy.vittify.presentation.ui.components.financial.VittifyMoneyText
import com.reddy.vittify.presentation.ui.components.financial.resolveCategoryIconSpec
import com.reddy.vittify.presentation.ui.components.foundation.VittifyHorizontalDivider
import com.reddy.vittify.presentation.ui.components.foundation.VittifyPlatter
import com.reddy.vittify.presentation.ui.components.foundation.VittifyScreenScaffold
import com.reddy.vittify.presentation.ui.components.foundation.VittifySectionHeader
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopAppBar
import com.reddy.vittify.presentation.ui.components.foundation.VittifyTopBarMode
import com.reddy.vittify.presentation.ui.components.inputs.VittifyColorPicker
import com.reddy.vittify.presentation.ui.components.inputs.VittifyTextField
import com.reddy.vittify.presentation.ui.components.overlays.VittifyConfirmDialog
import com.reddy.vittify.presentation.ui.components.overlays.VittifyDialogTone
import com.reddy.vittify.presentation.ui.components.overlays.VittifyIconPickerSheet
import com.reddy.vittify.presentation.ui.components.overlays.VittifyModalBottomSheet
import com.reddy.vittify.presentation.ui.features.profile.EditProfileSheet
import com.reddy.vittify.presentation.ui.features.profile.EditProfileState
import com.reddy.vittify.presentation.ui.theme.tokens.ListItemPosition
import com.reddy.vittify.presentation.ui.theme.tokens.VittifyTheme
import com.reddy.vittify.presentation.ui.util.ToastManager
import com.reddy.vittify.utils.IconResolutionUtils
import kotlinx.collections.immutable.persistentListOf
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private val LEDGER_DATE_FMT = DateTimeFormatter.ofPattern("MMM d, yyyy")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagsScreen(
    onNavigateBack: () -> Unit,
    onTagClick: (TagEntity) -> Unit = {},
    initialTab: TagType = TagType.PERSON,
    initialPersonId: Long? = null,
    showTopBar: Boolean = true,
    viewModel: TagsViewModel = hiltViewModel()
) {
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    val colors = VittifyTheme.colors
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(initialTab, initialPersonId) {
        viewModel.selectTab(initialTab)
        if (initialPersonId != null) viewModel.openPersonLedger(initialPersonId)
    }

    var editingTag by remember { mutableStateOf<TagEntity?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val isEditorOpen = showCreateSheet || editingTag != null

    if (!isEditorOpen) {
        uiState.errorMessage?.let { msg ->
            ToastManager.showError(msg)
            viewModel.clearError()
        }
    }

    val activeTab = if (!showTopBar) initialTab else uiState.selectedTab
    val currentList = if (activeTab == TagType.PERSON) uiState.people else uiState.tags
    val selectedPersonModel = uiState.selectedPersonId?.let { pid -> uiState.people.find { it.tag.id == pid } }

    if (isEditorOpen) {
        val editorType = editingTag?.type ?: activeTab
        if (editorType == TagType.PERSON) {
            val target = editingTag
            var personName by remember(target, showCreateSheet) { mutableStateOf(target?.name.orEmpty()) }
            var personImageUri by remember(target, showCreateSheet) {
                mutableStateOf(target?.iconName?.takeIf { it.isNotBlank() }?.let(Uri::parse))
            }
            var personBackgroundColor by remember(target, showCreateSheet) {
                mutableStateOf(target?.color?.let(::parseTagColorOrNull) ?: Color.Transparent)
            }
            EditProfileSheet(
                editState = EditProfileState(
                    editedUserName = personName,
                    editedProfileImageUri = personImageUri,
                    editedProfileBackgroundColor = personBackgroundColor,
                    hasChanges = true
                ),
                onNameChange = {
                    personName = it
                    if (uiState.errorMessage != null) viewModel.clearError()
                },
                onImageChange = { personImageUri = it },
                onBackgroundColorChange = { personBackgroundColor = it },
                onSave = {
                    val trimmedName = personName.trim()
                    if (trimmedName.isNotEmpty()) {
                        val colorHex = if (personBackgroundColor.alpha == 0f) {
                            ""
                        } else {
                            String.format("#%06X", 0xFFFFFF and personBackgroundColor.toArgb())
                        }
                        val avatarUri = personImageUri?.toString().orEmpty()
                        if (target == null) {
                            viewModel.createTag(
                                name = trimmedName,
                                type = TagType.PERSON,
                                color = colorHex,
                                iconName = avatarUri
                            ) {
                                showCreateSheet = false
                            }
                        } else {
                            viewModel.updateTag(
                                tag = target,
                                newName = trimmedName,
                                newColor = colorHex,
                                newIconName = avatarUri
                            ) {
                                editingTag = null
                            }
                        }
                    }
                },
                onDismiss = {
                    viewModel.clearError()
                    showCreateSheet = false
                    editingTag = null
                },
                title = if (target == null) "Add person" else "Edit person",
                namePlaceholder = "Mom, Dad, Rahul...",
                previewSubtitle = "Person preview",
                saveButtonText = if (target == null) "Save" else "Update",
                errorMessage = uiState.errorMessage,
                allowEmptyAvatar = true
            )
        } else {
            TagEditorSheet(
                existing = editingTag,
                errorMessage = uiState.errorMessage,
                onClearError = viewModel::clearError,
                onSave = { name, color, iconName ->
                    val target = editingTag
                    if (target == null) {
                        viewModel.createTag(name, TagType.TAG, color, iconName) {
                            showCreateSheet = false
                        }
                    } else {
                        viewModel.updateTag(target, name, color, iconName) {
                            editingTag = null
                        }
                    }
                },
                onDismiss = {
                    viewModel.clearError()
                    showCreateSheet = false
                    editingTag = null
                }
            )
        }
    }

    uiState.pendingDeleteTag?.let { target ->
        val warning = if (uiState.deleteWarningBudgets.isNotEmpty()) {
            "\"${target.name}\" is used by: ${uiState.deleteWarningBudgets.joinToString(", ")}. Deleting it removes that filter from those budgets (they will show ₹0 until edited). Consider archiving instead."
        } else {
            "Delete \"${target.name}\"? Existing transactions will stay intact, but links and balance entries for this entry will be removed."
        }
        VittifyConfirmDialog(
            title = "Delete ${if (target.type == TagType.PERSON) "person" else "tag"}?",
            message = warning,
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            tone = VittifyDialogTone.Destructive,
            onConfirm = viewModel::confirmDeleteTag,
            onDismiss = viewModel::cancelDeleteTag
        )
    }

    selectedPersonModel?.let { personModel ->
        PersonLedgerBottomSheet(
            model = personModel,
            currency = uiState.baseCurrency,
            entries = uiState.allLedgerEntriesByPerson[personModel.tag.id].orEmpty(),
            onViewTransactions = {
                viewModel.openPersonLedger(null)
                onTagClick(personModel.tag)
            },
            onAddEntry = { direction, amount, note, settledEntryId ->
                viewModel.addManualLedgerEntry(
                    personTagId = personModel.tag.id,
                    direction = direction,
                    amount = amount,
                    currency = uiState.baseCurrency,
                    note = note,
                    settledEntryId = settledEntryId
                )
            },
            onDeleteEntry = viewModel::deleteLedgerEntry,
            onDismiss = { viewModel.openPersonLedger(null) }
        )
    }

    val bodyList: @Composable (PaddingValues) -> Unit = { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = spacing.standard,
                end = spacing.standard,
                top = innerPadding.calculateTopPadding() + spacing.tight,
                bottom = innerPadding.calculateBottomPadding() + spacing.hero * 3
            ),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            item(key = "switcher") {
                if (showTopBar) {
                    VittifySegmentedSwitcher(
                        options = persistentListOf(
                            VittifySwitcherOption(TagType.PERSON, "People"),
                            VittifySwitcherOption(TagType.TAG, "Tags / Events")
                        ),
                        selected = activeTab,
                        onSelect = viewModel::selectTab
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VittifySectionHeader(
                            title = if (activeTab == TagType.PERSON) "People" else "Tags / Events",
                            modifier = Modifier.weight(1f)
                        )
                        VittifyChip(
                            label = if (uiState.showArchived) "Hide archived" else "Archived",
                            variant = VittifyChipVariant.Filter,
                            selected = uiState.showArchived,
                            compact = true,
                            onClick = viewModel::toggleShowArchived
                        )
                    }
                }
            }

            if (currentList.isEmpty()) {
                item(key = "empty") {
                    VittifyPlatter {
                        VittifyStateView(
                            mode = VittifyStateMode.Empty,
                            title = if (activeTab == TagType.PERSON) "No people added" else "No tags yet",
                            message = if (activeTab == TagType.PERSON) {
                                "Add family members or friends to track spending, counts, and balances."
                            } else {
                                "Create tags like Trips, Wedding, or Renovation to track multi-month events."
                            },
                            icon = if (activeTab == TagType.PERSON) Icons.Rounded.Person else Icons.Rounded.LocalOffer,
                            actionLabel = if (activeTab == TagType.PERSON) "Add person" else "Create tag",
                            actionIcon = Icons.Rounded.Add,
                            onAction = { showCreateSheet = true }
                        )
                    }
                }
            } else {
                itemsIndexed(currentList, key = { _, m -> m.tag.id }) { idx, model ->
                    val balance = model.balanceSummary
                    VittifyPlatter(
                        shape = VittifyTheme.shapes.forListPosition(ListItemPosition.from(idx, currentList.size)),
                        onClick = {
                            if (model.tag.type == TagType.PERSON) {
                                viewModel.openPersonLedger(model.tag.id)
                            } else {
                                onTagClick(model.tag)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(spacing.compact)
                        ) {
                            TagLeadingBadge(
                                tag = model.tag,
                                badgeSize = sizes.avatarSm,
                                iconSize = sizes.iconMd
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.micro),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = model.tag.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (model.tag.isArchived) {
                                        VittifyChip(
                                            label = "Archived",
                                            variant = VittifyChipVariant.StatusTag,
                                            compact = true
                                        )
                                    }
                                }
                                val countLabel = if (model.transactionCount == 1) "1 TXN" else "${model.transactionCount} TXNs"
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(spacing.tight),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VittifyMoneyText(
                                        money = MoneyFormatter.format(model.totalSpent, uiState.baseCurrency, FinancialTone.NEUTRAL),
                                        style = MaterialTheme.typography.bodySmall,
                                        showDirection = false
                                    )
                                    Text(
                                        text = "• $countLabel",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (balance != null && !balance.isSettled) {
                                    val netLabel = if (balance.netBalance > BigDecimal.ZERO) {
                                        "Owes you ${MoneyFormatter.format(balance.netBalance, balance.currency).formattedFull}"
                                    } else {
                                        "You owe ${MoneyFormatter.format(balance.netBalance.abs(), balance.currency).formattedFull}"
                                    }
                                    Text(
                                        text = netLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (balance.netBalance > BigDecimal.ZERO) colors.income else colors.expense
                                    )
                                }
                            }
                            VittifyIconButton(
                                icon = Icons.Rounded.Edit,
                                contentDescription = "Edit",
                                compactWidth = true,
                                onClick = { editingTag = model.tag }
                            )
                            VittifyIconButton(
                                icon = if (model.tag.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
                                contentDescription = if (model.tag.isArchived) "Unarchive" else "Archive",
                                compactWidth = true,
                                onClick = { viewModel.setArchived(model.tag.id, !model.tag.isArchived) }
                            )
                            VittifyIconButton(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete",
                                tintOverride = MaterialTheme.colorScheme.error,
                                compactWidth = true,
                                onClick = { viewModel.requestDeleteTag(model.tag) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showTopBar) {
        VittifyScreenScaffold(
            scrollBehavior = scrollBehavior,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            topBar = {
                VittifyTopAppBar(
                    scrollBehavior = scrollBehavior,
                    mode = VittifyTopBarMode.CollapsingLarge(
                        title = "People & Tags",
                        onBackClick = onNavigateBack,
                        actions = {
                            VittifyChip(
                                label = if (uiState.showArchived) "Hide archived" else "Archived",
                                variant = VittifyChipVariant.Filter,
                                selected = uiState.showArchived,
                                compact = true,
                                onClick = viewModel::toggleShowArchived
                            )
                        }
                    )
                )
            },
            floatingActionButton = {
                VittifyFab(
                    onClick = { showCreateSheet = true },
                    icon = Icons.Rounded.Add,
                    label = if (activeTab == TagType.PERSON) "Add person" else "New tag",
                    contentDescription = "Add",
                    expanded = true
                )
            }
        ) { innerPadding ->
            bodyList(innerPadding)
        }
    } else {
        Box(modifier = Modifier.fillMaxSize()) {
            bodyList(PaddingValues())
            VittifyFab(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(spacing.standard),
                onClick = { showCreateSheet = true },
                icon = Icons.Rounded.Add,
                label = if (activeTab == TagType.PERSON) "Add person" else "New tag",
                contentDescription = "Add",
                expanded = true
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TagEditorSheet(
    existing: TagEntity?,
    errorMessage: String?,
    onClearError: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val spacing = VittifyTheme.spacing
    val sizes = VittifyTheme.sizes
    val shapes = VittifyTheme.shapes
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var colorHex by remember(existing) {
        mutableStateOf(existing?.color?.takeIf { it.isNotBlank() } ?: TagRepository.defaultColorForType(TagType.TAG))
    }
    var iconName by remember(existing) { mutableStateOf(existing?.iconName.orEmpty()) }
    var showIconSelector by remember { mutableStateOf(false) }

    val fallbackColor = VittifyTheme.colors.transfer
    val parsedColor = remember(colorHex, fallbackColor) {
        parseTagColor(colorHex, fallbackColor)
    }
    val iconResId = remember(iconName, context) {
        if (iconName.isNotBlank()) IconResolutionUtils.nameToResId(context, iconName) else 0
    }
    val iconSpec = remember(context, iconName, iconResId) {
        resolveCategoryIconSpec(context, iconName, iconResId, Icons.Rounded.LocalOffer)
    }

    if (showIconSelector) {
        VittifyIconPickerSheet(
            selectedIconName = iconName,
            onIconSelected = { chosen -> iconName = chosen },
            onDismissRequest = { showIconSelector = false },
            title = "Select tag icon"
        )
    }

    VittifyModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(spacing.standard)
        ) {
            Text(
                text = if (existing == null) "Create tag" else "Edit tag",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )

            // Live chip preview platter (matching subcategory editor)
            VittifyPlatter(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(spacing.tight)
                ) {
                    Text(
                        text = "Preview",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    VittifyChip(
                        label = name.trim().ifEmpty { "Trips" },
                        variant = VittifyChipVariant.Action,
                        accentColor = parsedColor,
                        leadingContent = {
                            if (iconResId != 0) {
                                Icon(
                                    painter = painterResource(id = iconResId),
                                    contentDescription = null,
                                    tint = Color.Unspecified,
                                    modifier = Modifier.size(sizes.iconSm)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.LocalOffer,
                                    contentDescription = null,
                                    tint = parsedColor,
                                    modifier = Modifier.size(sizes.iconSm)
                                )
                            }
                        },
                        compact = true,
                        onClick = null
                    )
                }
            }

            // Icon picker badge + Name input
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(spacing.compact)
            ) {
                Box(
                    modifier = Modifier
                        .size(sizes.fabSize)
                        .clickable { showIconSelector = true },
                    contentAlignment = Alignment.Center
                ) {
                    VittifyCategoryBadge(
                        iconSpec = iconSpec,
                        badgeShape = VittifyBadgeShape.Squircle,
                        badgeSize = sizes.fabSize,
                        iconSize = sizes.iconLg,
                        containerColorOverride = parsedColor.copy(alpha = VittifyTheme.alpha.badgeContainer),
                        contentColorOverride = parsedColor
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(sizes.iconMd)
                            .clip(shapes.pill)
                            .background(MaterialTheme.colorScheme.primary)
                            .border(
                                width = sizes.borderFocused,
                                color = MaterialTheme.colorScheme.surface,
                                shape = shapes.pill
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Select tag icon",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(sizes.iconXxs)
                        )
                    }
                }

                VittifyTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        if (errorMessage != null) onClearError()
                    },
                    label = "Tag name",
                    placeholder = "Trips, Renovation...",
                    isRequired = true,
                    modifier = Modifier.weight(1f)
                )
            }

            if (!errorMessage.isNullOrBlank()) {
                Text(
                    text = errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            VittifyPlatter {
                VittifyColorPicker(
                    initialColor = remember(colorHex) {
                        runCatching { colorHex.toColorInt() }.getOrElse { 0xFF7C4DFF.toInt() }
                    },
                    onColorChanged = { colorInt ->
                        colorHex = String.format("#%06X", 0xFFFFFF and colorInt)
                    }
                )
            }

            VittifyButton(
                text = if (existing == null) "Save" else "Update",
                variant = VittifyButtonVariant.Primary,
                size = VittifyButtonSize.Large,
                state = if (name.isNotBlank()) VittifyButtonState.Default else VittifyButtonState.Disabled,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val trimmed = name.trim()
                    if (trimmed.isNotEmpty()) {
                        onSave(trimmed, colorHex, iconName)
                    }
                }
            )

            Spacer(modifier = Modifier.height(spacing.standard))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonLedgerBottomSheet(
    model: TagUsageUiModel,
    currency: String,
    entries: List<PersonLedgerEntryEntity>,
    onViewTransactions: () -> Unit,
    onAddEntry: (LedgerDirection, BigDecimal, String?, Long?) -> Unit,
    onDeleteEntry: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val spacing = VittifyTheme.spacing
    val colors = VittifyTheme.colors
    val balance = model.balanceSummary
    var showAddMode by remember { mutableStateOf<LedgerDirection?>(null) }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    VittifyModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = spacing.standard, vertical = spacing.tight),
            verticalArrangement = Arrangement.spacedBy(spacing.compact)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(spacing.compact),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TagLeadingBadge(
                        tag = model.tag,
                        badgeSize = VittifyTheme.sizes.avatarSm,
                        iconSize = VittifyTheme.sizes.iconMd
                    )
                    Column {
                        Text(
                            text = model.tag.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${MoneyFormatter.format(model.totalSpent, currency).formattedFull} • ${model.transactionCount} TXN",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                VittifyChip(
                    label = "View TXNs",
                    variant = VittifyChipVariant.Action,
                    compact = true,
                    onClick = onViewTransactions
                )
            }

            if (balance != null) {
                VittifyPlatter {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = when {
                                    balance.isSettled -> "Settled up"
                                    balance.netBalance > BigDecimal.ZERO -> "Owes you"
                                    else -> "You owe"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            VittifyMoneyText(
                                money = MoneyFormatter.format(
                                    balance.netBalance.abs(),
                                    balance.currency,
                                    when {
                                        balance.isSettled -> FinancialTone.NEUTRAL
                                        balance.netBalance > BigDecimal.ZERO -> FinancialTone.INCOME
                                        else -> FinancialTone.EXPENSE
                                    }
                                ),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                showDirection = false
                            )
                        }
                        if (!balance.isSettled) {
                            VittifyButton(
                                text = "Settle up",
                                leadingIcon = Icons.Rounded.Handshake,
                                variant = VittifyButtonVariant.Primary,
                                onClick = {
                                    showAddMode = if (balance.netBalance > BigDecimal.ZERO) {
                                        LedgerDirection.SETTLEMENT_RECEIVED
                                    } else {
                                        LedgerDirection.SETTLEMENT_PAID
                                    }
                                    amountText = balance.netBalance.abs().stripTrailingZeros().toPlainString()
                                    noteText = "Settlement"
                                }
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(spacing.tight)
            ) {
                VittifyButton(
                    text = "They owe me",
                    variant = VittifyButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        showAddMode = LedgerDirection.LENT
                        amountText = ""
                        noteText = ""
                    }
                )
                VittifyButton(
                    text = "I owe them",
                    variant = VittifyButtonVariant.Tonal,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        showAddMode = LedgerDirection.BORROWED
                        amountText = ""
                        noteText = ""
                    }
                )
            }

            showAddMode?.let { mode ->
                VittifyPlatter {
                    Column(verticalArrangement = Arrangement.spacedBy(spacing.tight)) {
                        Text(
                            text = when (mode) {
                                LedgerDirection.LENT -> "Add amount they owe you"
                                LedgerDirection.BORROWED -> "Add amount you owe them"
                                LedgerDirection.SETTLEMENT_RECEIVED -> "Record repayment received"
                                LedgerDirection.SETTLEMENT_PAID -> "Record repayment paid"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        VittifyTextField(
                            value = amountText,
                            onValueChange = { amountText = it },
                            label = "Amount",
                            placeholder = "0",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                        )
                        VittifyTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = "Note (optional)",
                            placeholder = "Cash, split dinner, settlement..."
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(spacing.tight)) {
                            VittifyButton(
                                text = "Cancel",
                                variant = VittifyButtonVariant.Tonal,
                                onClick = { showAddMode = null }
                            )
                            VittifyButton(
                                text = "Save entry",
                                variant = VittifyButtonVariant.Primary,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    val amt = amountText.trim().toBigDecimalOrNull()
                                    if (amt != null && amt > BigDecimal.ZERO) {
                                        onAddEntry(mode, amt, noteText.trim().ifBlank { null }, null)
                                        showAddMode = null
                                    }
                                }
                            )
                        }
                    }
                }
            }

            VittifySectionHeader(title = "Balance history")
            if (entries.isEmpty()) {
                Text(
                    text = "No lending, borrowing, or settlement entries yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = spacing.standard)
                )
            } else {
                VittifyPlatter(modifier = Modifier.padding(bottom = spacing.standard)) {
                    Column {
                        entries.forEachIndexed { idx, entry ->
                            val label = when (entry.direction) {
                                LedgerDirection.LENT -> "They owe you"
                                LedgerDirection.BORROWED -> "You owe them"
                                LedgerDirection.SETTLEMENT_RECEIVED -> "Repaid to you"
                                LedgerDirection.SETTLEMENT_PAID -> "You repaid"
                            }
                            val tone = when (entry.direction) {
                                LedgerDirection.LENT, LedgerDirection.SETTLEMENT_RECEIVED -> FinancialTone.INCOME
                                LedgerDirection.BORROWED, LedgerDirection.SETTLEMENT_PAID -> FinancialTone.EXPENSE
                            }
                            VittifyListItem(
                                headline = {
                                    Text(
                                        text = entry.note?.takeIf { it.isNotBlank() } ?: label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium
                                    )
                                },
                                supporting = {
                                    Text(
                                        text = "$label • ${entry.dateTime.format(LEDGER_DATE_FMT)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                trailing = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(spacing.micro)
                                    ) {
                                        VittifyMoneyText(
                                            money = MoneyFormatter.format(entry.amount, entry.currency, tone),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            showDirection = false
                                        )
                                        VittifyIconButton(
                                            icon = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete entry",
                                            tintOverride = MaterialTheme.colorScheme.error,
                                            compactWidth = true,
                                            onClick = { onDeleteEntry(entry.id) }
                                        )
                                    }
                                }
                            )
                            if (idx < entries.lastIndex) {
                                VittifyHorizontalDivider()
                            }
                        }
                    }
                }
            }
        }
    }
}
