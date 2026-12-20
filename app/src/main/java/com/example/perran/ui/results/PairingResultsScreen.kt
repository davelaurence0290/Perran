package com.example.perran.ui.results

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.perran.R
import com.example.perran.domain.model.GroupPairing
import com.example.perran.domain.model.MutualPairing
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.NodePairing
import com.example.perran.domain.model.PairingAssignment
import com.example.perran.domain.model.PairingMode
import com.example.perran.domain.model.PairingResult
import com.example.perran.domain.model.ResultsViewMode
import com.example.perran.domain.pairing.PairingConfig
import com.example.perran.ui.components.PerranTopBanner
import com.example.perran.ui.theme.PerranTheme

/**
 * Stateful container for the Pairing Results screen.
 * Supports both live generated runs and read-only viewing of a saved result via [savedResultId].
 */
@Composable
fun PairingResultsScreen(
    mode: PairingMode,
    nodes: List<Node>,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    savedResultId: String? = null,
    config: PairingConfig = PairingConfig.defaultFor(mode),
    viewModel: PairingResultsViewModel = viewModel(),
) {
    LaunchedEffect(savedResultId, mode, nodes, config) {
        if (savedResultId != null) {
            viewModel.initializeSavedResult(savedResultId)
        } else {
            viewModel.initialize(mode = mode, nodes = nodes, config = config)
        }
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.navigationEvents.collect { event ->
            when (event) {
                is PairingResultsNavigationEvent.NavigateBack -> onNavigateBack()
                is PairingResultsNavigationEvent.NavigateToDone -> onNavigateBack()
            }
        }
    }

    PairingResultsContent(
        uiState = uiState,
        onAction = viewModel::onAction,
        modifier = modifier,
    )
}

/**
 * Stateless Composable rendering the Results UI.
 */
@Composable
fun PairingResultsContent(
    uiState: PairingResultsUiState,
    onAction: (PairingResultsUserAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bannerTitle = if (uiState.isSavedResultView && !uiState.savedResultName.isNullOrBlank()) {
        uiState.savedResultName
    } else {
        stringResource(R.string.results_title)
    }

    val bannerSubtitle = when (uiState.mode) {
        PairingMode.TARGET -> stringResource(R.string.results_subtitle)
        PairingMode.MUTUAL -> stringResource(R.string.results_subtitle_mutual)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PerranTopBanner(
                title = bannerTitle,
                subtitle = bannerSubtitle,
                showBackButton = true,
                onBackClick = { onAction(PairingResultsUserAction.Back) },
                trailingContent = {
                    if (!uiState.isSavedResultView) {
                        if (uiState.canSaveResult) {
                            TextButton(
                                onClick = { onAction(PairingResultsUserAction.OpenSaveDialog) },
                                colors = ButtonDefaults.textButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            ) {
                                Icon(
                                    imageVector = if (uiState.savedResultName != null) {
                                        Icons.Default.BookmarkAdded
                                    } else {
                                        Icons.Default.BookmarkAdd
                                    },
                                    contentDescription = stringResource(R.string.results_save_desc),
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.results_save_button),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }

                        IconButton(onClick = { onAction(PairingResultsUserAction.Regenerate) }) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = stringResource(R.string.results_regenerate_desc),
                                tint = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                },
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
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (!uiState.isSavedResultView) {
                        OutlinedButton(
                            onClick = { onAction(PairingResultsUserAction.Regenerate) },
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.results_regenerate_button),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    Button(
                        onClick = { onAction(PairingResultsUserAction.Done) },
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
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.results_done_button),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            // View Mode Selector dynamically driven by mode/strategy capabilities
            ResultsViewModeSelectorBar(
                availableModes = uiState.availableViewModes,
                selectedMode = uiState.viewMode,
                onSelectMode = { onAction(PairingResultsUserAction.SelectViewMode(it)) },
                savedName = if (!uiState.isSavedResultView) uiState.savedResultName else null,
            )

            // Results Content Area
            if (uiState.errorMessage != null) {
                ResultsUnsolvableState(
                    message = uiState.errorMessage,
                    showRegenerate = !uiState.isSavedResultView,
                    onRegenerate = { onAction(PairingResultsUserAction.Regenerate) },
                )
            } else if (uiState.assignments.isEmpty()) {
                ResultsEmptyState()
            } else {
                when (uiState.viewMode) {
                    ResultsViewMode.ROW -> RowResultsView(assignments = uiState.assignments)
                    ResultsViewMode.NODE -> NodeCircuitPlaceholderView()
                }
            }
        }
    }

    if (uiState.isSaveDialogVisible) {
        SaveResultDialog(
            onDismiss = { onAction(PairingResultsUserAction.DismissSaveDialog) },
            onConfirm = { name -> onAction(PairingResultsUserAction.SaveResult(name)) },
        )
    }
}

@Composable
private fun ResultsViewModeSelectorBar(
    availableModes: List<ResultsViewMode>,
    selectedMode: ResultsViewMode,
    onSelectMode: (ResultsViewMode) -> Unit,
    savedName: String?,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                availableModes.forEach { modeOption ->
                    val isSelected = selectedMode == modeOption
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectMode(modeOption) },
                        enabled = modeOption.isAvailable,
                        label = {
                            Text(
                                text = stringResource(modeOption.labelRes),
                                style = if (modeOption.isAvailable) {
                                    MaterialTheme.typography.labelLarge
                                } else {
                                    MaterialTheme.typography.labelMedium
                                },
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        shape = RoundedCornerShape(20.dp),
                    )
                }
            }

            if (!savedName.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Default.BookmarkAdded,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.results_saved_badge, savedName),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SaveResultDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var text by remember { mutableStateOf("") }
    val trimmed = text.trim()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.results_save_dialog_title),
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
                    text = stringResource(R.string.results_save_dialog_confirm),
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

@Composable
private fun ResultsUnsolvableState(
    message: String,
    showRegenerate: Boolean,
    onRegenerate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.errorContainer,
            modifier = Modifier.size(56.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = stringResource(R.string.results_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        if (showRegenerate) {
            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = onRegenerate,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                ),
            ) {
                Text(text = stringResource(R.string.results_regenerate_button))
            }
        }
    }
}

@Composable
private fun ResultsEmptyState(
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.results_empty_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = stringResource(R.string.results_empty_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun RowResultsView(
    assignments: List<PairingAssignment>,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                val summaryPluralRes = if (assignments.firstOrNull() is GroupPairing) {
                    R.plurals.results_summary_groups_count
                } else {
                    R.plurals.results_summary_count
                }
                Text(
                    text = pluralStringResource(
                        id = summaryPluralRes,
                        count = assignments.size,
                        assignments.size,
                    ),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        items(assignments) { assignment ->
            when (assignment) {
                is NodePairing -> PairingRowCard(pairing = assignment)
                is MutualPairing -> MutualPairingRowCard(pairing = assignment)
                is GroupPairing -> GroupPairingCard(group = assignment)
            }
        }
    }
}

@Composable
private fun NodeCircuitPlaceholderView(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.results_node_view_placeholder),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Card displaying a single source-to-target node pairing assignment.
 * Format: [Node name] (right arrow) [Target node name]
 */
@Composable
fun PairingRowCard(
    pairing: NodePairing,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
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
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // Source Node (Left side)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = pairing.source.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = pairing.source.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Directional Arrow (Center)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = stringResource(R.string.results_arrow_content_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Target Node (Right side)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = pairing.target.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = pairing.target.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Card displaying a reciprocal two-way [MutualPairing] assignment.
 * Matches [PairingRowCard]'s two-column layout with a centered bi-directional arrow.
 */
@Composable
fun MutualPairingRowCard(
    pairing: MutualPairing,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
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
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            // First Node (Left side)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = pairing.first.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = pairing.first.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Bi-directional Arrow (Center)
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .size(32.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = stringResource(R.string.results_mutual_content_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            // Second Node (Right side)
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
            ) {
                Text(
                    text = pairing.second.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )

                Spacer(modifier = Modifier.width(12.dp))

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(40.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = pairing.second.name.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Card displaying a [GroupPairing] partition as a single-column vertical list of members.
 */
@Composable
fun GroupPairingCard(
    group: GroupPairing,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.results_group_title, group.groupNumber),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )

                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                ) {
                    Text(
                        text = pluralStringResource(
                            id = R.plurals.results_group_member_count,
                            count = group.members.size,
                            group.members.size,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            group.members.forEachIndexed { index, member ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(34.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = member.name.take(1).uppercase(),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (index < group.members.lastIndex) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }
}

@Preview(name = "Pairing Results - Light Theme", showBackground = true)
@Composable
private fun PairingResultsScreenPreviewLight() {
    val alice = Node(id = "1", name = "Alice")
    val bob = Node(id = "2", name = "Bob")
    val charlie = Node(id = "3", name = "Charlie")
    val dana = Node(id = "4", name = "Dana")

    val samplePairings = listOf(
        NodePairing(source = alice, target = bob),
        NodePairing(source = bob, target = charlie),
        NodePairing(source = charlie, target = dana),
        NodePairing(source = dana, target = alice),
    )

    PerranTheme(darkTheme = false) {
        PairingResultsContent(
            uiState = PairingResultsUiState(
                mode = PairingMode.TARGET,
                viewMode = ResultsViewMode.ROW,
                result = PairingResult(
                    mode = PairingMode.TARGET,
                    assignments = samplePairings,
                ),
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Pairing Results - Read-Only Saved View", showBackground = true)
@Composable
private fun PairingResultsSavedViewPreview() {
    val alice = Node(id = "1", name = "Alice")
    val bob = Node(id = "2", name = "Bob")
    val charlie = Node(id = "3", name = "Charlie")

    val samplePairings = listOf(
        NodePairing(source = alice, target = bob),
        NodePairing(source = bob, target = charlie),
        NodePairing(source = charlie, target = alice),
    )

    PerranTheme(darkTheme = false) {
        PairingResultsContent(
            uiState = PairingResultsUiState(
                mode = PairingMode.TARGET,
                viewMode = ResultsViewMode.ROW,
                isSavedResultView = true,
                savedResultName = "Holiday Exchange 2026",
                result = PairingResult(
                    mode = PairingMode.TARGET,
                    assignments = samplePairings,
                    label = "Holiday Exchange 2026",
                ),
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Pairing Results - Mutual Pairs", showBackground = true)
@Composable
private fun PairingResultsMutualPairsPreview() {
    val alice = Node(id = "1", name = "Alice")
    val bob = Node(id = "2", name = "Bob")
    val charlie = Node(id = "3", name = "Charlie")
    val dana = Node(id = "4", name = "Dana")

    PerranTheme(darkTheme = false) {
        PairingResultsContent(
            uiState = PairingResultsUiState(
                mode = PairingMode.MUTUAL,
                viewMode = ResultsViewMode.ROW,
                availableViewModes = listOf(ResultsViewMode.ROW),
                result = PairingResult(
                    mode = PairingMode.MUTUAL,
                    assignments = listOf(
                        MutualPairing(first = alice, second = bob),
                        MutualPairing(first = charlie, second = dana),
                    ),
                ),
            ),
            onAction = {},
        )
    }
}

@Preview(name = "Pairing Results - Mutual Groups", showBackground = true)
@Composable
private fun PairingResultsMutualGroupsPreview() {
    val nodes = listOf("Alice", "Bob", "Charlie", "Dana", "Evan", "Fiona")
        .mapIndexed { i, name -> Node(id = "${i + 1}", name = name) }

    PerranTheme(darkTheme = false) {
        PairingResultsContent(
            uiState = PairingResultsUiState(
                mode = PairingMode.MUTUAL,
                viewMode = ResultsViewMode.ROW,
                availableViewModes = listOf(ResultsViewMode.ROW),
                result = PairingResult(
                    mode = PairingMode.MUTUAL,
                    assignments = listOf(
                        GroupPairing(groupNumber = 1, members = nodes.subList(0, 3)),
                        GroupPairing(groupNumber = 2, members = nodes.subList(3, 6)),
                    ),
                ),
            ),
            onAction = {},
        )
    }
}
