package com.example.perran.ui.saved

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.SavedResultSummary
import com.example.perran.ui.components.PerranTopBanner
import com.example.perran.ui.theme.PerranTheme
import java.text.DateFormat
import java.util.Date

/**
 * Stateful container for the Saved Results screen.
 */
@Composable
fun SavedResultsScreen(
    viewModel: SavedResultsViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToSavedResult: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is SavedResultsNavigationEvent.NavigateBack -> onNavigateBack()
                is SavedResultsNavigationEvent.NavigateToSavedResult -> {
                    onNavigateToSavedResult(event.resultId)
                }
            }
        }
    }

    SavedResultsContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

private sealed interface SavedResultDialogType {
    data class Rename(val item: SavedResultSummary) : SavedResultDialogType
    data class DeleteConfirm(val item: SavedResultSummary) : SavedResultDialogType
}

/**
 * Stateless Composable rendering the list of saved pairing result sets.
 */
@Composable
fun SavedResultsContent(
    uiState: SavedResultsUiState,
    onAction: (SavedResultsUserAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeDialog by remember { mutableStateOf<SavedResultDialogType?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PerranTopBanner(
                title = stringResource(R.string.saved_results_title),
                subtitle = stringResource(R.string.saved_results_subtitle),
                showBackButton = true,
                onBackClick = { onAction(SavedResultsUserAction.Back) },
            )
        },
    ) { innerPadding ->
        if (!uiState.isLoading && uiState.results.isEmpty()) {
            SavedResultsEmptyState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(
                    items = uiState.results,
                    key = { it.id },
                ) { item ->
                    SavedResultCard(
                        item = item,
                        onClick = { onAction(SavedResultsUserAction.OpenResult(item.id)) },
                        onRenameClick = { activeDialog = SavedResultDialogType.Rename(item) },
                        onDeleteClick = { activeDialog = SavedResultDialogType.DeleteConfirm(item) },
                    )
                }
            }
        }
    }

    when (val dialog = activeDialog) {
        is SavedResultDialogType.Rename -> {
            RenameSavedResultDialog(
                initialName = dialog.item.name,
                onDismiss = { activeDialog = null },
                onConfirm = { newName ->
                    onAction(
                        SavedResultsUserAction.RenameResult(
                            resultId = dialog.item.id,
                            newName = newName,
                        )
                    )
                    activeDialog = null
                },
            )
        }

        is SavedResultDialogType.DeleteConfirm -> {
            AlertDialog(
                onDismissRequest = { activeDialog = null },
                title = {
                    Text(
                        text = stringResource(
                            R.string.saved_results_dialog_delete_title,
                            dialog.item.name,
                        ),
                        fontWeight = FontWeight.Bold,
                    )
                },
                text = {
                    Text(text = stringResource(R.string.saved_results_dialog_delete_message))
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            onAction(SavedResultsUserAction.DeleteResult(dialog.item.id))
                            activeDialog = null
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.saved_results_dialog_confirm_delete),
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                },
                dismissButton = {
                    TextButton(onClick = { activeDialog = null }) {
                        Text(text = stringResource(R.string.results_save_dialog_cancel))
                    }
                },
            )
        }

        null -> Unit
    }
}

@Composable
private fun SavedResultsEmptyState(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            modifier = Modifier.size(64.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.saved_results_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.saved_results_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun SavedResultCard(
    item: SavedResultSummary,
    onClick: () -> Unit,
    onRenameClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val modeTitle = stringResource(item.mode.titleRes)
    val modeLabel = if (item.mode == PairingMode.MUTUAL && item.groupSize > 2) {
        stringResource(R.string.saved_results_mutual_group_size_format, modeTitle, item.groupSize)
    } else {
        modeTitle
    }
    val countPluralRes = if (item.mode == PairingMode.MUTUAL && item.groupSize > 2) {
        R.plurals.saved_results_groups_count
    } else {
        R.plurals.saved_results_pairings_count
    }
    val countText = pluralStringResource(
        id = countPluralRes,
        count = item.assignmentCount,
        item.assignmentCount,
    )
    val formattedDate = remember(item.createdAtEpochMillis) {
        if (item.createdAtEpochMillis > 0L) {
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(item.createdAtEpochMillis))
        } else {
            ""
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = when {
                            item.mode == PairingMode.TARGET -> Icons.AutoMirrored.Rounded.ArrowForward
                            item.groupSize > 2 -> Icons.Default.Group
                            else -> Icons.Default.SwapHoriz
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(4.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = modeLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }

                    Text(
                        text = if (formattedDate.isNotEmpty()) {
                            "$countText · $formattedDate"
                        } else {
                            countText
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            IconButton(
                onClick = onRenameClick,
                modifier = Modifier.size(36.dp),
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(
                        R.string.saved_results_rename_desc,
                        item.name,
                    ),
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
                    contentDescription = stringResource(
                        R.string.saved_results_delete_desc,
                        item.name,
                    ),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun RenameSavedResultDialog(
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
                text = stringResource(R.string.saved_results_dialog_rename_title),
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(text = stringResource(R.string.results_save_dialog_name_label)) },
                placeholder = {
                    Text(text = stringResource(R.string.results_save_dialog_name_placeholder))
                },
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
                    text = stringResource(R.string.saved_results_dialog_confirm_rename),
                    fontWeight = FontWeight.SemiBold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.results_save_dialog_cancel))
            }
        },
    )
}

@Preview(name = "Saved Results - Populated", showBackground = true)
@Composable
private fun SavedResultsPopulatedPreview() {
    PerranTheme(darkTheme = false) {
        SavedResultsContent(
            uiState = SavedResultsUiState(
                isLoading = false,
                results = listOf(
                    SavedResultSummary(
                        id = "1",
                        name = "Family Gift Exchange 2026",
                        mode = PairingMode.TARGET,
                        groupSize = 1,
                        assignmentCount = 6,
                        createdAtEpochMillis = 1766275200000L,
                    ),
                    SavedResultSummary(
                        id = "2",
                        name = "Friday Ping Pong",
                        mode = PairingMode.MUTUAL,
                        groupSize = 2,
                        assignmentCount = 4,
                        createdAtEpochMillis = 1766188800000L,
                    ),
                    SavedResultSummary(
                        id = "3",
                        name = "Trivia Squads",
                        mode = PairingMode.MUTUAL,
                        groupSize = 3,
                        assignmentCount = 3,
                        createdAtEpochMillis = 1766102400000L,
                    ),
                ),
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Saved Results - Empty", showBackground = true)
@Composable
private fun SavedResultsEmptyPreview() {
    PerranTheme(darkTheme = false) {
        SavedResultsContent(
            uiState = SavedResultsUiState(
                isLoading = false,
                results = emptyList(),
            ),
            onAction = {},
        )
    }
}
