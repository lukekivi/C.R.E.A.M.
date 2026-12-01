package com.lucaskivi.cream.screens.institutions

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.lucaskivi.cream.link.rememberInstitutionLinkLauncher
import com.lucaskivi.cream.screens.institutions.components.InstitutionsContent
import com.lucaskivi.cream.screens.institutions.components.InstitutionsDialog
import com.lucaskivi.cream.ui.LocalDataContainer
import com.lucaskivi.cream.ui.event.EventsEffect

/**
 * Lists the user's linked institutions with their accounts and balances, and lets the user
 * link a new one, pull to refresh, disconnect one, and open an account.
 *
 * @param onNavigateBack Called when the user leaves the screen.
 * @param onAccountClick Called with an account's ID when the user taps that account.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstitutionsScreen(
    onNavigateBack: () -> Unit,
    onAccountClick: (String) -> Unit,
) {
    val dataContainer = LocalDataContainer.current
    val viewModel: InstitutionsViewModel = viewModel(factory = InstitutionsViewModel.factory(dataContainer))
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val linkLauncher = rememberInstitutionLinkLauncher(viewModel::onLinkResult)

    EventsEffect(viewModel.events) { event ->
        when (event) {
            is InstitutionsEvent.OpenLink -> {
                linkLauncher.launch(event.linkToken)
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Institutions") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            if (uiState.isLinkEnabled) {
                FloatingActionButton(onClick = viewModel::linkInstitution) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Link an institution",
                    )
                }
            }
        },
    ) { innerPadding ->
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            InstitutionsContent(
                data = uiState.content,
                isLinkEnabled = uiState.isLinkEnabled,
                onLinkInstitution = viewModel::linkInstitution,
                onDisconnect = viewModel::requestDisconnect,
                onAccountClick = onAccountClick,
            )
        }
    }

    uiState.dialog?.let { dialog ->
        InstitutionsDialog(
            data = dialog,
            onConfirmDisconnect = viewModel::confirmDisconnect,
            onDismiss = viewModel::dismissDialog,
        )
    }
}
