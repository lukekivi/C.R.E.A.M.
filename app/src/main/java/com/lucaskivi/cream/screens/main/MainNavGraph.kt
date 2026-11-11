package com.lucaskivi.cream.screens.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import com.lucaskivi.cream.navigation.MainRoute
import com.lucaskivi.cream.screens.accountdetail.accountDetailEntry
import com.lucaskivi.cream.screens.home.homeEntry
import com.lucaskivi.cream.screens.institutions.institutionsEntry
import com.lucaskivi.cream.screens.loading.loadingEntry
import com.lucaskivi.cream.screens.login.loginEntry
import com.lucaskivi.cream.screens.register.registerEntry
import com.lucaskivi.cream.ui.LocalDataContainer

/**
 * Root navigation graph for the app.
 *
 * Observes auth state via [MainViewModel] and redirects to [MainRoute.Login] or
 * [MainRoute.Home] once initialization is complete. Each entry's ViewModels are scoped to that
 * entry and cleared when it leaves the back stack.
 */
@Composable
fun MainNavGraph() {
    val dataContainer = LocalDataContainer.current
    val viewModel: MainViewModel = viewModel(
        factory = MainViewModel.factory(dataContainer)
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val backStack = remember { mutableStateListOf<MainRoute>(MainRoute.Loading) }

    LaunchedEffect(uiState) {
        val destination = when (uiState) {
            MainUiState.Loading -> null
            MainUiState.SignedOut -> MainRoute.Login
            MainUiState.SignedIn -> MainRoute.Home
        }
        destination?.let {
            backStack.clear()
            backStack.add(it)
        }
    }

    NavDisplay(
        backStack = backStack,
        onBack = { backStack.removeLastOrNull() },
        entryDecorators = listOf(
            rememberSaveableStateHolderNavEntryDecorator(),
            rememberViewModelStoreNavEntryDecorator(),
        ),
        entryProvider = entryProvider {
            loadingEntry()
            loginEntry(onNavigateToRegister = { backStack.add(MainRoute.Register) })
            registerEntry(onNavigateBack = { backStack.removeLastOrNull() })
            homeEntry(onNavigateToInstitutions = { backStack.add(MainRoute.Institutions) })
            institutionsEntry(
                onNavigateBack = { backStack.removeLastOrNull() },
                onAccountClick = { accountId -> backStack.add(MainRoute.AccountDetail(accountId)) },
            )
            accountDetailEntry(onNavigateBack = { backStack.removeLastOrNull() })
        }
    )
}
