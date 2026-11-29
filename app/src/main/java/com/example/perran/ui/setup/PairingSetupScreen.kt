package com.example.perran.ui.setup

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.perran.R
import com.example.perran.domain.model.Node
import com.example.perran.domain.model.PairingMode
import com.example.perran.ui.components.PerranTopBanner
import com.example.perran.ui.theme.PerranTheme

/**
 * Stateful container for the Pairing Setup screen.
 */
@Composable
fun PairingSetupScreen(
    mode: PairingMode,
    onNavigateBack: () -> Unit,
    onNavigateToAddNode: () -> Unit,
    onNavigateToEditNode: (String) -> Unit,
    onNavigateToResults: (PairingMode) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: PairingSetupViewModel = viewModel()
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
        modifier = modifier
    )
}

/**
 * Stateless Composable rendering the Pairing Setup UI.
 */
@Composable
fun PairingSetupContent(
    uiState: PairingSetupUiState,
    onAction: (PairingSetupUserAction) -> Unit,
    modifier: Modifier = Modifier
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            PerranTopBanner(
                title = stringResource(uiState.mode.titleRes),
                subtitle = stringResource(R.string.setup_subtitle),
                showBackButton = true,
                onBackClick = { onAction(PairingSetupUserAction.ClickBack) }
            )
        },
        bottomBar = {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp)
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
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.setup_go_button),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Section Header with + Icon and Clear All Button
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.setup_section_nodes_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = uiState.nodes.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                            )
                        }

                        // Clear All button next to count badge
                        if (uiState.nodes.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            TextButton(
                                onClick = { onAction(PairingSetupUserAction.ClearAllNodes) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                modifier = Modifier.height(30.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.setup_clear_all),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    // + icon to add new node
                    FilledIconButton(
                        onClick = { onAction(PairingSetupUserAction.ClickAddNode) },
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = stringResource(R.string.setup_add_node_desc)
                        )
                    }
                }
            }

            // Minimum nodes notification if fewer than 2
            if (uiState.nodes.size < PairingSetupViewModel.MIN_NODES_REQUIRED) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.setup_min_nodes_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // Empty State
            if (uiState.nodes.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 40.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Text(
                                text = stringResource(R.string.setup_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = stringResource(R.string.setup_empty_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // List of Selected Nodes
                items(uiState.nodes, key = { it.id }) { node ->
                    NodeItemCard(
                        node = node,
                        nodeNamesMap = uiState.nodeNamesMap,
                        onEditClick = { onAction(PairingSetupUserAction.ClickEditNode(node.id)) },
                        onDeleteClick = { onAction(PairingSetupUserAction.RemoveNode(node.id)) }
                    )
                }
            }
        }
    }
}

/**
 * Card representing an individual node in the pairing pool.
 */
@Composable
fun NodeItemCard(
    node: Node,
    nodeNamesMap: Map<String, String>,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val exclusionNames = node.exclusionIds.mapNotNull { nodeNamesMap[it] }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEditClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Initial Avatar Circle
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(42.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = node.name.take(1).uppercase(),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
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
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(2.dp))

                if (exclusionNames.isEmpty()) {
                    Text(
                        text = stringResource(R.string.setup_no_exclusions),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = pluralStringResource(
                                id = R.plurals.setup_exclusions_count,
                                count = exclusionNames.size,
                                exclusionNames.size,
                                exclusionNames.joinToString(", ")
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                }
            }

            // Edit & Delete actions
            IconButton(
                onClick = onEditClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = stringResource(R.string.setup_edit_node_desc, node.name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = stringResource(R.string.setup_delete_node_desc, node.name),
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(20.dp)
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
                isGoEnabled = false
            ),
            onAction = {}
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
        // Node with a long list of exclusions that truncates with ellipses
        Node(
            id = "4",
            name = "Dana",
            exclusionIds = setOf("1", "2", "3", "5", "6", "7")
        ),
        Node(id = "5", name = "Evan", exclusionIds = emptySet()),
        Node(id = "6", name = "Fiona", exclusionIds = emptySet()),
        Node(id = "7", name = "George", exclusionIds = emptySet())
    )

    PerranTheme(darkTheme = false) {
        PairingSetupContent(
            uiState = PairingSetupUiState(
                mode = PairingMode.TARGET,
                nodes = sampleNodes,
                isGoEnabled = true
            ),
            onAction = {}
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
        Node(
            id = "4",
            name = "Dana",
            exclusionIds = setOf("1", "2", "3", "5", "6", "7")
        ),
        Node(id = "5", name = "Evan", exclusionIds = emptySet())
    )

    PerranTheme(darkTheme = true) {
        PairingSetupContent(
            uiState = PairingSetupUiState(
                mode = PairingMode.TARGET,
                nodes = sampleNodes,
                isGoEnabled = true
            ),
            onAction = {}
        )
    }
}
