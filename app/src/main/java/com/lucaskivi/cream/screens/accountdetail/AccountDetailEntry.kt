package com.lucaskivi.cream.screens.accountdetail

import androidx.navigation3.runtime.EntryProviderScope
import com.lucaskivi.cream.navigation.MainRoute

/**
 * Registers the [MainRoute.AccountDetail] entry.
 *
 * @param onNavigateBack Forwarded to [AccountDetailScreen] for its back action.
 */
fun EntryProviderScope<MainRoute>.accountDetailEntry(
    onNavigateBack: () -> Unit,
) {
    entry<MainRoute.AccountDetail> { route ->
        AccountDetailScreen(
            accountId = route.accountId,
            onNavigateBack = onNavigateBack,
        )
    }
}
