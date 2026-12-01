package com.lucaskivi.cream.screens.accountdetail.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/**
 * The Account detail screen's body: a progress indicator until the account loads, then its list,
 * or an error if the account can't be shown.
 *
 * @param data What the body shows.
 */
@Composable
fun AccountDetailContent(
    data: AccountDetailContentData,
) {
    when (data) {
        AccountDetailContentData.Loading -> LoadingState()
        is AccountDetailContentData.Loaded -> AccountDetailList(data.items)
        is AccountDetailContentData.Error -> ErrorState(data.message)
    }
}

/**
 * What an [AccountDetailContent] shows.
 */
sealed interface AccountDetailContentData {

    /**
     * The account can't be shown.
     *
     * @property message Human-readable error message.
     */
    data class Error(
        val message: String,
    ) : AccountDetailContentData

    /**
     * The account has loaded.
     *
     * @property items The account's list, top to bottom.
     */
    data class Loaded(
        val items: List<AccountDetailListItem>,
    ) : AccountDetailContentData

    /**
     * The account hasn't loaded yet.
     */
    data object Loading : AccountDetailContentData
}

/**
 * Centered error message shown in place of the account. Scrollable so pull to refresh still works
 * on it.
 *
 * @param message Human-readable error message.
 */
@Composable
private fun ErrorState(
    message: String,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Centered progress indicator shown until the account loads.
 */
@Composable
private fun LoadingState() {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.fillMaxSize(),
    ) {
        CircularProgressIndicator()
    }
}
