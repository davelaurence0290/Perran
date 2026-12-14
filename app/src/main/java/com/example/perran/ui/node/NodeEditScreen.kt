package com.example.perran.ui.node

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.perran.R
import com.example.perran.domain.model.Node
import com.example.perran.ui.components.PerranTopBanner
import com.example.perran.ui.theme.PerranTheme

/**
 * Stateful container for the New / Edit Node screen.
 */
@Composable
fun NodeEditScreen(
    nodeToEdit: Node?,
    allPoolNodes: List<Node>,
    onNodeSavedAndContinue: (node: Node, mutualExclusionIds: Set<String>, removedMutualExclusionIds: Set<String>) -> Unit,
    onNodeSavedAndExit: (node: Node, mutualExclusionIds: Set<String>, removedMutualExclusionIds: Set<String>) -> Unit,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    sessionKey: String? = null,
    viewModel: NodeEditViewModel = viewModel(key = sessionKey),
) {
    LaunchedEffect(nodeToEdit) {
        viewModel.initialize(nodeToEdit, allPoolNodes)
    }

    LaunchedEffect(allPoolNodes) {
        viewModel.updatePoolNodes(allPoolNodes)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is NodeEditNavigationEvent.NodeSavedAndContinue -> onNodeSavedAndContinue(
                    event.node,
                    event.mutualExclusionIds,
                    event.removedMutualExclusionIds,
                )
                is NodeEditNavigationEvent.NodeSavedAndExit -> onNodeSavedAndExit(
                    event.node,
                    event.mutualExclusionIds,
                    event.removedMutualExclusionIds,
                )
                is NodeEditNavigationEvent.NavigateBack -> onNavigateBack()
            }
        }
    }

    NodeEditContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * Stateless Composable rendering the New / Edit Node form.
 */
@Composable
fun NodeEditContent(
    uiState: NodeEditUiState,
    onAction: (NodeEditUserAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scrollState = rememberScrollState()
    val nameFocusRequester = remember { FocusRequester() }

    // Automatically focus the Name input when opening a new form or resetting after Save & Next
    LaunchedEffect(uiState.isEditMode, uiState.formResetCount) {
        if (!uiState.isEditMode) {
            scrollState.animateScrollTo(0)
            nameFocusRequester.requestFocus()
        }
    }

    // Focus the Name input when the user taps the Edit button next to the node dropdown
    LaunchedEffect(uiState.isEditMode, uiState.isEditingName) {
        if (uiState.isEditMode && uiState.isEditingName) {
            nameFocusRequester.requestFocus()
        }
    }

    val bannerSubtitle = if (!uiState.isEditMode && uiState.addedCountInSession > 0) {
        pluralStringResource(
            id = R.plurals.node_edit_subtitle_added_count,
            count = uiState.addedCountInSession,
            uiState.addedCountInSession,
        )
    } else {
        stringResource(R.string.node_edit_subtitle)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PerranTopBanner(
                title = if (uiState.isEditMode) {
                    stringResource(R.string.node_edit_title_edit)
                } else {
                    stringResource(R.string.node_edit_title_new)
                },
                subtitle = bannerSubtitle,
                showBackButton = true,
                onBackClick = { onAction(NodeEditUserAction.Cancel) },
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
            ) {
                if (uiState.isEditMode) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                    ) {
                        Button(
                            onClick = { onAction(NodeEditUserAction.DoneEditing) },
                            enabled = uiState.isSaveEnabled,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.node_edit_done_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                } else {
                    // Continuous add mode: "Done" returns to Setup, "Save & Next" resets for another node
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        OutlinedButton(
                            onClick = { onAction(NodeEditUserAction.DoneAdding) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.node_edit_done_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }

                        Button(
                            onClick = { onAction(NodeEditUserAction.SaveAndAddAnother) },
                            enabled = uiState.isSaveEnabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.node_edit_save_next_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // Name Field (Dropdown + Edit toggle in Edit Mode, TextField in New Mode)
            Column {
                Text(
                    text = stringResource(R.string.node_edit_name_label),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (uiState.isEditMode) {
                    EditModeNameField(
                        name = uiState.name,
                        nameError = uiState.nameError,
                        isEditingName = uiState.isEditingName,
                        otherPoolNodes = uiState.availablePoolNodes,
                        nameFocusRequester = nameFocusRequester,
                        onSelectNode = { onAction(NodeEditUserAction.SelectNodeToEdit(it)) },
                        onStartEditingName = { onAction(NodeEditUserAction.StartEditingName) },
                        onFinishEditingName = { onAction(NodeEditUserAction.FinishEditingName) },
                        onNameChange = { onAction(NodeEditUserAction.UpdateName(it)) },
                    )
                } else {
                    OutlinedTextField(
                        value = uiState.name,
                        onValueChange = { onAction(NodeEditUserAction.UpdateName(it)) },
                        placeholder = {
                            Text(text = stringResource(R.string.node_edit_name_placeholder))
                        },
                        singleLine = true,
                        isError = uiState.nameError != null,
                        supportingText = if (uiState.nameError != null) {
                            { Text(text = uiState.nameError) }
                        } else null,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingIcon = {
                            if (uiState.name.isNotEmpty()) {
                                IconButton(onClick = { onAction(NodeEditUserAction.UpdateName("")) }) {
                                    Icon(
                                        imageVector = Icons.Default.Clear,
                                        contentDescription = stringResource(R.string.node_edit_exclusions_clear_search_desc),
                                    )
                                }
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done,
                        ),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(nameFocusRequester),
                    )
                }
            }

            // Exclusions Section
            Column {
                Text(
                    text = stringResource(R.string.node_edit_exclusions_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = stringResource(R.string.node_edit_exclusions_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Chips field for selected exclusions
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                    ) {
                        if (uiState.selectedExclusionNodes.isEmpty()) {
                            Text(
                                text = stringResource(R.string.node_edit_exclusions_empty_chips),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                modifier = Modifier.padding(vertical = 4.dp),
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                uiState.selectedExclusionNodes.forEach { excludedNode ->
                                    val isMutual = uiState.isMutualExclusion(excludedNode.id)
                                    InputChip(
                                        selected = true,
                                        onClick = { onAction(NodeEditUserAction.ToggleMutualExclusion(excludedNode.id)) },
                                        label = {
                                            Text(
                                                text = if (isMutual) {
                                                    stringResource(R.string.node_edit_exclusion_chip_mutual, excludedNode.name)
                                                } else {
                                                    excludedNode.name
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = if (isMutual) Icons.Default.SwapHoriz else Icons.Default.Block,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                        trailingIcon = {
                                            Box(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        onAction(NodeEditUserAction.RemoveExclusion(excludedNode.id))
                                                    }
                                                    .padding(2.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Clear,
                                                    contentDescription = stringResource(
                                                        R.string.node_edit_exclusions_remove_chip_desc,
                                                        excludedNode.name,
                                                    ),
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        },
                                        colors = InputChipDefaults.inputChipColors(
                                            selectedContainerColor = if (isMutual) {
                                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f)
                                            } else {
                                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
                                            },
                                            selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                        ),
                                        border = if (isMutual) {
                                            InputChipDefaults.inputChipBorder(
                                                enabled = true,
                                                selected = true,
                                                selectedBorderColor = MaterialTheme.colorScheme.error.copy(alpha = 0.45f),
                                                selectedBorderWidth = 1.dp,
                                            )
                                        } else {
                                            null
                                        },
                                        shape = RoundedCornerShape(8.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Search Box for Exclusions
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { onAction(NodeEditUserAction.UpdateSearchQuery(it)) },
                    placeholder = {
                        Text(text = stringResource(R.string.node_edit_exclusions_search_placeholder))
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = stringResource(R.string.node_edit_exclusions_search_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onAction(NodeEditUserAction.UpdateSearchQuery("")) }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.node_edit_exclusions_clear_search_desc),
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Search Results List
                if (uiState.availablePoolNodes.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.node_edit_exclusions_no_other_nodes),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else if (uiState.filteredSearchResults.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(
                                R.string.node_edit_exclusions_no_matches,
                                uiState.searchQuery,
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                } else {
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            uiState.filteredSearchResults.forEachIndexed { index, candidateNode ->
                                val isExcluded = uiState.selectedExclusionIds.contains(candidateNode.id)
                                val isMutual = uiState.isMutualExclusion(candidateNode.id)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable {
                                            onAction(NodeEditUserAction.ToggleExclusion(candidateNode.id))
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = candidateNode.name.take(1).uppercase(),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Text(
                                            text = candidateNode.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        MutualExclusionToggle(
                                            isMutual = isMutual,
                                            candidateName = candidateNode.name,
                                            onToggle = {
                                                onAction(NodeEditUserAction.ToggleMutualExclusion(candidateNode.id))
                                            },
                                        )

                                        Checkbox(
                                            checked = isExcluded,
                                            onCheckedChange = {
                                                onAction(NodeEditUserAction.ToggleExclusion(candidateNode.id))
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = MaterialTheme.colorScheme.error,
                                                checkmarkColor = MaterialTheme.colorScheme.onError,
                                            ),
                                        )
                                    }
                                }

                                if (index < uiState.filteredSearchResults.lastIndex) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Name selector dropdown paired with an inline edit button for Edit Node mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditModeNameField(
    name: String,
    nameError: String?,
    isEditingName: Boolean,
    otherPoolNodes: List<Node>,
    nameFocusRequester: FocusRequester,
    onSelectNode: (String) -> Unit,
    onStartEditingName: () -> Unit,
    onFinishEditingName: () -> Unit,
    onNameChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var isDropdownExpanded by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (isEditingName) {
                OutlinedTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = {
                        Text(text = stringResource(R.string.node_edit_name_placeholder))
                    },
                    singleLine = true,
                    isError = nameError != null,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingIcon = {
                        if (name.isNotEmpty()) {
                            IconButton(onClick = { onNameChange("") }) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = stringResource(R.string.node_edit_exclusions_clear_search_desc),
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { onFinishEditingName() },
                    ),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(nameFocusRequester),
                )
            } else {
                ExposedDropdownMenuBox(
                    expanded = isDropdownExpanded,
                    onExpandedChange = { isDropdownExpanded = it },
                    modifier = Modifier.weight(1f),
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = stringResource(R.string.node_edit_name_switch_desc),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = isDropdownExpanded)
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                    )

                    ExposedDropdownMenu(
                        expanded = isDropdownExpanded,
                        onDismissRequest = { isDropdownExpanded = false },
                    ) {
                        if (otherPoolNodes.isEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = stringResource(R.string.node_edit_name_no_other_nodes),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                },
                                enabled = false,
                                onClick = {},
                            )
                        } else {
                            otherPoolNodes.forEach { poolNode ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = poolNode.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    leadingIcon = {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                                            modifier = Modifier.size(30.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = poolNode.name.take(1).uppercase(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                )
                                            }
                                        }
                                    },
                                    onClick = {
                                        isDropdownExpanded = false
                                        onSelectNode(poolNode.id)
                                    },
                                )
                            }
                        }
                    }
                }
            }

            FilledTonalIconButton(
                onClick = {
                    isDropdownExpanded = false
                    if (isEditingName) {
                        onFinishEditingName()
                    } else {
                        onStartEditingName()
                    }
                },
                enabled = !isEditingName || name.isNotBlank(),
                shape = RoundedCornerShape(12.dp),
                colors = if (isEditingName) {
                    IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                } else {
                    IconButtonDefaults.filledTonalIconButtonColors()
                },
                modifier = Modifier.size(52.dp),
            ) {
                Icon(
                    imageVector = if (isEditingName) Icons.Default.Check else Icons.Default.Edit,
                    contentDescription = if (isEditingName) {
                        stringResource(R.string.node_edit_name_done_desc)
                    } else {
                        stringResource(R.string.node_edit_name_edit_desc)
                    },
                )
            }
        }

        if (isEditingName && nameError != null) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = nameError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(start = 16.dp),
            )
        }
    }
}

/**
 * Compact toggle pill allowing one-tap mutual exclusion selection or conversion back to one-way.
 */
@Composable
private fun MutualExclusionToggle(
    isMutual: Boolean,
    candidateName: String,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val toggleDesc = stringResource(R.string.node_edit_exclusion_mutual_toggle_desc, candidateName)
    val containerColor = if (isMutual) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        Color.Transparent
    }
    val contentColor = if (isMutual) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
    }
    val borderColor = if (isMutual) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .semantics {
                contentDescription = toggleDesc
                role = Role.Switch
                selected = isMutual
            }
            .clickable(onClick = onToggle),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Default.SwapHoriz,
                contentDescription = null,
                tint = if (isMutual) MaterialTheme.colorScheme.error else contentColor,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = stringResource(R.string.node_edit_exclusion_mutual_label),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isMutual) FontWeight.Bold else FontWeight.Medium,
                color = contentColor,
            )
        }
    }
}

@Preview(name = "New - Continuous Add Mode", showBackground = true)
@Composable
private fun NodeEditScreenNewPreview() {
    val samplePool = listOf(
        Node(id = "1", name = "Alice"),
        Node(id = "2", name = "Bob"),
        Node(id = "3", name = "Charlie"),
    )

    PerranTheme(darkTheme = false) {
        NodeEditContent(
            uiState = NodeEditUiState(
                isEditMode = false,
                name = "Dana",
                availablePoolNodes = samplePool,
                selectedExclusionIds = setOf("2", "3"),
                mutualExclusionIds = setOf("2"),
                isSaveEnabled = true,
                addedCountInSession = 2,
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Edit - Populated & Filtered - Light", showBackground = true)
@Composable
private fun NodeEditScreenEditPreviewLight() {
    val samplePool = listOf(
        Node(id = "2", name = "Bob"),
        Node(id = "3", name = "Charlie"),
        Node(id = "4", name = "Dana"),
    )

    PerranTheme(darkTheme = false) {
        NodeEditContent(
            uiState = NodeEditUiState(
                isEditMode = true,
                nodeId = "1",
                name = "Alice",
                availablePoolNodes = samplePool,
                selectedExclusionIds = setOf("2", "4"),
                mutualExclusionIds = setOf("2"),
                searchQuery = "",
                isSaveEnabled = true,
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Edit - Populated - Dark", showBackground = true)
@Composable
private fun NodeEditScreenEditPreviewDark() {
    val samplePool = listOf(
        Node(id = "2", name = "Bob"),
        Node(id = "3", name = "Charlie"),
    )

    PerranTheme(darkTheme = true) {
        NodeEditContent(
            uiState = NodeEditUiState(
                isEditMode = true,
                nodeId = "1",
                name = "Alice",
                availablePoolNodes = samplePool,
                selectedExclusionIds = setOf("2"),
                mutualExclusionIds = setOf("2"),
                isSaveEnabled = true,
            ),
            onAction = {},
        )
    }
}
