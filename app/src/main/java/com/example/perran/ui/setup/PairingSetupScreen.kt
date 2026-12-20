package com.example.perran.ui.setup

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.perran.R
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodeGroup
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.pairing.PairingConfig
import com.example.perran.ui.components.PerranTopBanner
import com.example.perran.ui.theme.PerranTheme

/**
 * Stateful container for the Pairing Setup screen.
 */
@Composable
fun PairingSetupScreen(
    mode: PairingMode,
    viewModel: PairingSetupViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAddNode: () -> Unit,
    onNavigateToEditNode: (String) -> Unit,
    onNavigateToResults: (PairingMode) -> Unit,
    modifier: Modifier = Modifier,
) {
    LaunchedEffect(mode) {
        viewModel.setPairingMode(mode)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is PairingSetupNavigationEvent.NavigateBack -> onNavigateBack()
                is PairingSetupNavigationEvent.NavigateToAddNode -> onNavigateToAddNode()
                is PairingSetupNavigationEvent.NavigateToEditNode -> onNavigateToEditNode(event.nodeId)
                is PairingSetupNavigationEvent.NavigateToResults -> onNavigateToResults(event.mode)
            }
        }
    }

    PairingSetupContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * Stateless Composable rendering the Pairing Setup UI.
 */
@Composable
fun PairingSetupContent(
    uiState: PairingSetupUiState,
    onAction: (PairingSetupUserAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    val quickAddFocusRequester = remember { FocusRequester() }
    var isQuickAddFocused by remember { mutableStateOf(false) }
    var activeGroupDialog by remember { mutableStateOf<GroupDialogType?>(null) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0

    // Keep the inline quick-add input visible and focused whenever a new node is appended above it
    LaunchedEffect(uiState.nodes.size, isQuickAddFocused) {
        if (isQuickAddFocused) {
            val lastIndex = (listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)
            listState.animateScrollToItem(lastIndex)
            quickAddFocusRequester.requestFocus()
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PerranTopBanner(
                title = stringResource(uiState.mode.titleRes),
                subtitle = stringResource(R.string.setup_subtitle),
                showBackButton = true,
                onBackClick = { onAction(PairingSetupUserAction.ClickBack) },
            )
        },
        bottomBar = {
            // Hide Go bar while typing inline so the node list and quick-add box have full vertical room
            if (!(isImeVisible && isQuickAddFocused)) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding(),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        Button(
                            onClick = { onAction(PairingSetupUserAction.ClickGo) },
                            enabled = uiState.isGoEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Text(
                                text = stringResource(R.string.setup_go_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Saved Node Group selector card across all pairing modes
            item(key = "node_group_selector") {
                NodeGroupSelectorCard(
                    savedGroups = uiState.savedGroups,
                    activeGroup = uiState.activeGroup,
                    onSelectGroup = { groupId ->
                        onAction(PairingSetupUserAction.SelectGroup(groupId))
                    },
                    onSaveAsNewGroupClick = {
                        activeGroupDialog = GroupDialogType.SavePoolAsNew
                    },
                    onNewEmptyGroupClick = {
                        activeGroupDialog = GroupDialogType.CreateEmpty
                    },
                    onRenameGroupClick = {
                        uiState.activeGroup?.let { group ->
                            activeGroupDialog = GroupDialogType.Rename(currentName = group.name)
                        }
                    },
                    onDeleteGroupClick = {
                        uiState.activeGroup?.let { group ->
                            activeGroupDialog = GroupDialogType.DeleteConfirm(groupName = group.name)
                        }
                    },
                )
            }

            // Group Size stepper card when Mutual Pairing mode is selected
            if (uiState.mode == PairingMode.MUTUAL) {
                item(key = "group_size_selector") {
                    MutualGroupSizeCard(
                        groupSize = uiState.groupSize,
                        onDecrease = {
                            onAction(PairingSetupUserAction.UpdateGroupSize(uiState.groupSize - 1))
                        },
                        onIncrease = {
                            onAction(PairingSetupUserAction.UpdateGroupSize(uiState.groupSize + 1))
                        },
                    )
                }
            }

            // Section Header with + Icon and Clear All Button
            item(key = "section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.setup_section_nodes_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                        ) {
                            Text(
                                text = uiState.nodes.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
                            )
                        }

                        // Clear All button next to count badge
                        if (uiState.nodes.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = { onAction(PairingSetupUserAction.ClearAllNodes) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.setup_clear_all),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    // + icon to open full New Node form (Option 2 continuous add flow)
                    FilledIconButton(
                        onClick = { onAction(PairingSetupUserAction.ClickAddNode) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier.size(38.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.setup_add_node_desc),
                        )
                    }
                }
            }

            // Pool size validation notice when minimum or multiple-of-group-size is not met
            if (uiState.nodes.size < uiState.minNodesRequired) {
                item(key = "min_nodes_notice") {
                    SetupNoticeBanner(
                        message = pluralStringResource(
                            id = R.plurals.setup_min_nodes_notice,
                            count = uiState.minNodesRequired,
                            uiState.minNodesRequired,
                        ),
                    )
                }
            } else if (!uiState.isPoolMultipleOfGroupSize) {
                item(key = "multiple_nodes_notice") {
                    SetupNoticeBanner(
                        message = stringResource(
                            id = R.string.setup_multiple_nodes_notice,
                            uiState.nodes.size,
                            uiState.groupSize,
                        ),
                    )
                }
            }

            // Empty State guidance
            if (uiState.nodes.isEmpty()) {
                item(key = "empty_state") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        ),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.size(56.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp),
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = stringResource(R.string.setup_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            Text(
                                text = stringResource(R.string.setup_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            } else {
                // List of Selected Nodes
                items(uiState.nodes, key = { it.id }) { node ->
                    NodeItemCard(
                        node = node,
                        nodesById = uiState.nodesById,
                        onEditClick = { onAction(PairingSetupUserAction.ClickEditNode(node.id)) },
                        onDeleteClick = { onAction(PairingSetupUserAction.RemoveNode(node.id)) },
                    )
                }
            }

            // Inline Quick-Add Placeholder Card (Option 1 rapid entry)
            item(key = "quick_add_placeholder") {
                QuickAddNodeField(
                    value = uiState.quickAddName,
                    isSubmittable = uiState.isQuickAddSubmittable,
                    onValueChange = { onAction(PairingSetupUserAction.UpdateQuickAddName(it)) },
                    onSubmit = {
                        if (uiState.isQuickAddSubmittable) {
                            onAction(PairingSetupUserAction.SubmitQuickAddNode)
                            quickAddFocusRequester.requestFocus()
                        } else {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    },
                    focusRequester = quickAddFocusRequester,
                    onFocusChanged = { focused -> isQuickAddFocused = focused },
                )
            }
        }
    }

    when (val dialog = activeGroupDialog) {
        is GroupDialogType.SavePoolAsNew -> {
            GroupNameInputDialog(
                title = stringResource(R.string.setup_group_dialog_save_title),
                confirmLabel = stringResource(R.string.setup_group_dialog_confirm_save),
                initialName = "",
                onDismiss = { activeGroupDialog = null },
                onConfirm = { name ->
                    onAction(PairingSetupUserAction.SavePoolAsNewGroup(name))
                    activeGroupDialog = null
                },
            )
        }

        is GroupDialogType.CreateEmpty -> {
            GroupNameInputDialog(
                title = stringResource(R.string.setup_group_dialog_new_title),
                confirmLabel = stringResource(R.string.setup_group_dialog_confirm_create),
                initialName = "",
                onDismiss = { activeGroupDialog = null },
                onConfirm = { name ->
                    onAction(PairingSetupUserAction.CreateNewEmptyGroup(name))
                    activeGroupDialog = null
                },
            )
        }

        is GroupDialogType.Rename -> {
            GroupNameInputDialog(
                title = stringResource(R.string.setup_group_dialog_rename_title),
                confirmLabel = stringResource(R.string.setup_group_dialog_confirm_rename),
                initialName = dialog.currentName,
                onDismiss = { activeGroupDialog = null },
                onConfirm = { newName ->
                    onAction(PairingSetupUserAction.RenameActiveGroup(newName))
                    activeGroupDialog = null
                },
            )
        }

        is GroupDialogType.DeleteConfirm -> {
            AlertDialog(
                onDismissRequest = { activeGroupDialog = null },
                title = {
                    Text(
                        text = stringResource(R.string.setup_group_dialog_delete_title, dialog.groupName),
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Text(text = stringResource(R.string.setup_group_dialog_delete_message))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onAction(PairingSetupUserAction.DeleteActiveGroup)
                            activeGroupDialog = null
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.setup_group_dialog_confirm_delete),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeGroupDialog = null }) {
                        Text(text = stringResource(R.string.setup_group_dialog_cancel))
                    }
                },
            )
        }

        null -> Unit
    }
}

/**
 * Inline text field styled to match node cards for rapid sequential entry.
 * Pressing keyboard Done when non-blank saves the node and retains focus on the new blank box;
 * pressing Done when blank dismisses the keyboard.
 */
@Composable
fun QuickAddNodeField(
    value: String,
    isSubmittable: Boolean,
    onValueChange: (String) -> Unit,
    onSubmit: () -> Unit,
    focusRequester: FocusRequester,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = {
            Text(
                text = stringResource(R.string.setup_quick_add_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        },
        leadingIcon = {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.size(34.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.PersonAdd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        trailingIcon = {
            if (isSubmittable) {
                FilledIconButton(
                    onClick = onSubmit,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier.size(32.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = stringResource(R.string.setup_quick_add_submit_desc),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Words,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(
            onDone = { onSubmit() },
        ),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
        ),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { focusState -> onFocusChanged(focusState.isFocused) },
    )
}

/**
 * Card representing an individual node in the pairing pool.
 */
@Composable
fun NodeItemCard(
    node: Node,
    nodesById: Map<String, Node>,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val exclusionLabels = node.exclusionIds.mapNotNull { excludedId ->
        val excludedNode = nodesById[excludedId] ?: return@mapNotNull null
        if (node.id in excludedNode.exclusionIds) {
            stringResource(R.string.setup_exclusion_mutual_format, excludedNode.name)
        } else {
            excludedNode.name
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEditClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Initial Avatar Circle
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = node.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Node Name and Exclusions
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = node.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(2.dp))

                if (exclusionLabels.isEmpty()) {
                    Text(
                        text = stringResource(R.string.setup_no_exclusions),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.setup_exclusions_count,
                                count = exclusionLabels.size,
                                exclusionLabels.size,
                                exclusionLabels.joinToString(", "),
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }
            }

            // Edit & Delete actions
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(R.string.setup_edit_node_desc, node.name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.setup_delete_node_desc, node.name),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Preview(name = "Pairing Setup - Empty State", showBackground = true)
@Composable
private fun PairingSetupScreenEmptyPreview() {
    PerranTheme(darkTheme = false) {
        PairingSetupContent(
            uiState = PairingSetupUiState(
                mode = PairingMode.TARGET,
                nodes = emptyList(),
                isGoEnabled = false,
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Pairing Setup - Populated - Light", showBackground = true)
@Composable
private fun PairingSetupScreenPopulatedPreviewLight() {
    val sampleNodes = listOf(
        Node(id = "1", name = "Alice", exclusionIds = setOf("2")),
        Node(id = "2", name = "Bob", exclusionIds = setOf("1")),
        Node(id = "3", name = "Charlie", exclusionIds = emptySet()),
        Node(
            id = "4",
            name = "Dana",
            exclusionIds = setOf("1", "2", "3", "5", "6", "7"),
        ),
        Node(id = "5", name = "Evan", exclusionIds = emptySet()),
        Node(id = "6", name = "Fiona", exclusionIds = emptySet()),
        Node(id = "7", name = "George", exclusionIds = emptySet()),
    )

    PerranTheme(darkTheme = false) {
        PairingSetupContent(
            uiState = PairingSetupUiState(
                mode = PairingMode.TARGET,
                nodes = sampleNodes,
                quickAddName = "Hannah",
                isGoEnabled = true,
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Pairing Setup - Populated - Dark", showBackground = true)
@Composable
private fun PairingSetupScreenPopulatedPreviewDark() {
    val sampleNodes = listOf(
        Node(id = "1", name = "Alice", exclusionIds = setOf("2")),
        Node(id = "2", name = "Bob", exclusionIds = setOf("1")),
        Node(id = "3", name = "Charlie", exclusionIds = emptySet()),
    )

    PerranTheme(darkTheme = true) {
        PairingSetupContent(
            uiState = PairingSetupUiState(
                mode = PairingMode.TARGET,
                nodes = sampleNodes,
                isGoEnabled = true,
            ),
            onAction = {},
        )
    }
}

@Composable
private fun MutualGroupSizeCard(
    groupSize: Int,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.setup_group_size_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.setup_group_size_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalIconButton(
                    onClick = onDecrease,
                    enabled = groupSize > PairingConfig.Mutual.MIN_GROUP_SIZE,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Remove,
                        contentDescription = stringResource(R.string.setup_group_size_decrease_desc),
                        modifier = Modifier.size(18.dp),
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = groupSize.toString(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = onIncrease,
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = stringResource(R.string.setup_group_size_increase_desc),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupNoticeBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

@Preview(name = "Pairing Setup - Mutual Mode", showBackground = true)
@Composable
private fun PairingSetupScreenMutualPreview() {
    val sampleNodes = listOf(
        Node(id = "1", name = "Alice"),
        Node(id = "2", name = "Bob"),
        Node(id = "3", name = "Charlie"),
    )

    PerranTheme(darkTheme = false) {
        PairingSetupContent(
            uiState = PairingSetupUiState(
                mode = PairingMode.MUTUAL,
                groupSize = 2,
                savedGroups = listOf(
                    NodeGroup(id = "g1", name = "Friday League"),
                    NodeGroup(id = "g2", name = "Family Exchange"),
                ),
                activeGroupId = "g1",
                nodes = sampleNodes,
                isGoEnabled = false,
            ),
            onAction = {},
        )
    }
}

private sealed interface GroupDialogType {
    data object SavePoolAsNew : GroupDialogType
    data object CreateEmpty : GroupDialogType
    data class Rename(val currentName: String) : GroupDialogType
    data class DeleteConfirm(val groupName: String) : GroupDialogType
}

/**
 * Card providing a dropdown selector to load, save, rename, or delete named [NodeGroup] pools.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NodeGroupSelectorCard(
    savedGroups: List<NodeGroup>,
    activeGroup: NodeGroup?,
    onSelectGroup: (String?) -> Unit,
    onSaveAsNewGroupClick: () -> Unit,
    onNewEmptyGroupClick: () -> Unit,
    onRenameGroupClick: () -> Unit,
    onDeleteGroupClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val activeLabel = activeGroup?.name ?: stringResource(R.string.setup_group_unsaved_pool)

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ExposedDropdownMenuBox(
                expanded = expanded,
                onExpandedChange = { expanded = !expanded },
                modifier = Modifier.weight(1f),
            ) {
                OutlinedTextField(
                    value = activeLabel,
                    onValueChange = {},
                    readOnly = true,
                    singleLine = true,
                    label = { Text(text = stringResource(R.string.setup_group_label)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier
                        .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                        .fillMaxWidth(),
                )

                ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.setup_group_unsaved_pool),
                                fontWeight = if (activeGroup == null) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        trailingIcon = {
                            if (activeGroup == null) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            onSelectGroup(null)
                        },
                    )

                    if (savedGroups.isNotEmpty()) {
                        HorizontalDivider()
                        savedGroups.forEach { group ->
                            val isSelected = activeGroup?.id == group.id
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = group.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                },
                                trailingIcon = {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                onClick = {
                                    expanded = false
                                    onSelectGroup(group.id)
                                },
                            )
                        }
                    }

                    HorizontalDivider()

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.BookmarkAdd,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        text = { Text(text = stringResource(R.string.setup_group_menu_save_as_new)) },
                        onClick = {
                            expanded = false
                            onSaveAsNewGroupClick()
                        },
                    )

                    DropdownMenuItem(
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.CreateNewFolder,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        },
                        text = { Text(text = stringResource(R.string.setup_group_menu_new_empty)) },
                        onClick = {
                            expanded = false
                            onNewEmptyGroupClick()
                        },
                    )
                }
            }

            if (activeGroup == null) {
                FilledTonalIconButton(
                    onClick = onSaveAsNewGroupClick,
                    modifier = Modifier.size(42.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.BookmarkAdd,
                        contentDescription = stringResource(R.string.setup_group_save_desc),
                        modifier = Modifier.size(20.dp),
                    )
                }
            } else {
                FilledTonalIconButton(
                    onClick = onRenameGroupClick,
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = stringResource(R.string.setup_group_rename_desc),
                        modifier = Modifier.size(18.dp),
                    )
                }

                FilledTonalIconButton(
                    onClick = onDeleteGroupClick,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                    modifier = Modifier.size(40.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = stringResource(R.string.setup_group_delete_desc),
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun GroupNameInputDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember(initialName) { mutableStateOf(initialName) }
    val trimmed = text.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = title,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(text = stringResource(R.string.setup_group_dialog_name_label)) },
                placeholder = { Text(text = stringResource(R.string.setup_group_dialog_name_placeholder)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (trimmed.isNotBlank()) {
                            onConfirm(trimmed)
                        }
                    },
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(trimmed) },
                enabled = trimmed.isNotBlank(),
            ) {
                Text(
                    text = confirmLabel,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.setup_group_dialog_cancel))
            }
        },
    )
}
