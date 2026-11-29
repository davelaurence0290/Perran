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
import com.example.perran.domain.model.PairingMode
import com.example.perran.ui.mode.ModeSelectionScreen
import com.example.perran.ui.navigation.PerranScreen
import com.example.perran.ui.node.NodeEditScreen
import com.example.perran.ui.setup.PairingSetupScreen
import com.example.perran.ui.setup.PairingSetupViewModel
import com.example.perran.ui.theme.PerranTheme

/**
 * Single Activity container for the Perran application.
 * Manages the top-level backstack and renders active Compose screens.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PerranTheme {
                PerranAppNavigation()
            }
        }
    }
}

/**
 * Top-level application navigation container managing the screen backstack.
 */
@Composable
fun PerranAppNavigation(
    modifier: Modifier = Modifier,
    pairingSetupViewModel: PairingSetupViewModel = viewModel()
) {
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
                    onNavigateToSetup = { mode: PairingMode ->
                        backstack.add(PerranScreen.PairingSetup(mode))
                    }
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
                        backstack.add(PerranScreen.NodeEdit(null))
                    },
                    onNavigateToEditNode = { nodeId ->
                        backstack.add(PerranScreen.NodeEdit(nodeId))
                    },
                    onNavigateToResults = { _ ->
                        backstack.add(PerranScreen.PairingResults())
                    }
                )
            }

            is PerranScreen.NodeEdit -> {
                val nodeToEdit = currentScreen.nodeId?.let { id ->
                    setupUiState.nodes.find { it.id == id }
                }

                NodeEditScreen(
                    nodeToEdit = nodeToEdit,
                    allPoolNodes = setupUiState.nodes,
                    onNodeSaved = { savedNode ->
                        pairingSetupViewModel.upsertNode(savedNode)
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    },
                    onNavigateBack = {
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    }
                )
            }

            is PerranScreen.PairingResults -> {
                com.example.perran.ui.results.PairingResultsScreen(
                    mode = setupUiState.mode,
                    nodes = setupUiState.nodes,
                    onNavigateBack = {
                        if (backstack.size > 1) {
                            backstack.removeAt(backstack.lastIndex)
                        }
                    }
                )
            }
        }
    }
}
