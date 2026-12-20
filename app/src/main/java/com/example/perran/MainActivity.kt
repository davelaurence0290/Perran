package com.example.perran

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.perran.di.PerranContainer
import com.example.perran.domain.model.PairingMode
import com.example.perran.ui.mode.ModeSelectionScreen
import com.example.perran.ui.mode.ModeSelectionViewModel
import com.example.perran.ui.navigation.PerranScreen
import com.example.perran.ui.node.NodeEditScreen
import com.example.perran.ui.results.PairingResultsScreen
import com.example.perran.ui.results.PairingResultsViewModel
import com.example.perran.ui.saved.SavedResultsScreen
import com.example.perran.ui.saved.SavedResultsViewModel
import com.example.perran.ui.setup.PairingSetupScreen
import com.example.perran.ui.setup.PairingSetupViewModel
import com.example.perran.ui.theme.PerranTheme

/**
 * Single Activity container for the Perran application.
 * Injects the application-level [PerranContainer], manages the top-level backstack,
 * and renders active Compose screens.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appContainer = (application as PerranApplication).container

        setContent {
            PerranTheme {
                PerranAppNavigation(appContainer = appContainer)
            }
        }
    }
}

/**
 * Top-level application navigation container managing the screen backstack.
 */
@Composable
fun PerranAppNavigation(
    appContainer: PerranContainer,
    modifier: Modifier = Modifier,
) {
    val modeSelectionViewModel: ModeSelectionViewModel = viewModel(
        factory = ModeSelectionViewModel.factory(
            userSettingsRepository = appContainer.userSettingsRepository,
            savedResultRepository = appContainer.savedResultRepository,
        ),
    )
    val pairingSetupViewModel: PairingSetupViewModel = viewModel(
        factory = PairingSetupViewModel.factory(
            nodeGroupRepository = appContainer.nodeGroupRepository,
            userSettingsRepository = appContainer.userSettingsRepository,
            pairingEngine = appContainer.pairingEngine,
        ),
    )

    val backstack = remember { mutableStateListOf<PerranScreen>(PerranScreen.ModeSelection) }
    val currentScreen = backstack.lastOrNull() ?: PerranScreen.ModeSelection
    val setupUiState by pairingSetupViewModel.uiState.collectAsStateWithLifecycle()

    // Handle system back navigation
    BackHandler(enabled = backstack.size > 1) {
        backstack.removeAt(backstack.lastIndex)
    }

    Surface(modifier = modifier.fillMaxSize()) {
        when (currentScreen) {
            is PerranScreen.ModeSelection -> {
                ModeSelectionScreen(
                    viewModel = modeSelectionViewModel,
                    onNavigateToSetup = { mode: PairingMode ->
                        backstack.add(PerranScreen.PairingSetup(mode))
                    },
                    onNavigateToSavedResults = {
                        backstack.add(PerranScreen.SavedResults)
                    },
                )
            }

            is PerranScreen.SavedResults -> {
                val savedResultsViewModel: SavedResultsViewModel = viewModel(
                    factory = SavedResultsViewModel.factory(appContainer.savedResultRepository),
                )
                SavedResultsScreen(
                    viewModel = savedResultsViewModel,
                    onNavigateBack = {
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    },
                    onNavigateToSavedResult = { resultId ->
                        backstack.add(PerranScreen.PairingResults(savedResultId = resultId))
                    },
                )
            }

            is PerranScreen.PairingSetup -> {
                PairingSetupScreen(
                    mode = currentScreen.mode,
                    viewModel = pairingSetupViewModel,
                    onNavigateBack = {
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    },
                    onNavigateToAddNode = {
                        backstack.add(PerranScreen.NodeEdit(nodeId = null))
                    },
                    onNavigateToEditNode = { nodeId ->
                        backstack.add(PerranScreen.NodeEdit(nodeId = nodeId))
                    },
                    onNavigateToResults = { _ ->
                        backstack.add(PerranScreen.PairingResults())
                    },
                )
            }

            is PerranScreen.NodeEdit -> {
                val nodeToEdit = currentScreen.nodeId?.let { id ->
                    setupUiState.nodes.find { it.id == id }
                }

                NodeEditScreen(
                    nodeToEdit = nodeToEdit,
                    allPoolNodes = setupUiState.nodes,
                    sessionKey = currentScreen.sessionKey,
                    onNodeSavedAndContinue = { savedNode, mutualIds, removedMutualIds ->
                        pairingSetupViewModel.saveNode(
                            node = savedNode,
                            mutualExclusionIds = mutualIds,
                            removedMutualExclusionIds = removedMutualIds,
                        )
                    },
                    onNodeSavedAndExit = { savedNode, mutualIds, removedMutualIds ->
                        pairingSetupViewModel.saveNode(
                            node = savedNode,
                            mutualExclusionIds = mutualIds,
                            removedMutualExclusionIds = removedMutualIds,
                        )
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    },
                    onNavigateBack = {
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    },
                )
            }

            is PerranScreen.PairingResults -> {
                val resultsViewModel: PairingResultsViewModel = viewModel(
                    key = "${currentScreen.pairingRunId}_${currentScreen.savedResultId.orEmpty()}",
                    factory = PairingResultsViewModel.factory(
                        pairingEngine = appContainer.pairingEngine,
                        savedResultRepository = appContainer.savedResultRepository,
                    ),
                )

                PairingResultsScreen(
                    mode = setupUiState.mode,
                    nodes = setupUiState.nodes,
                    savedResultId = currentScreen.savedResultId,
                    config = setupUiState.pairingConfig,
                    viewModel = resultsViewModel,
                    onNavigateBack = {
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    },
                )
            }
        }
    }
}
