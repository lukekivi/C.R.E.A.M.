package com.lucaskivi.cream.screens.institutions.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.lucaskivi.cream.core.institution.model.LinkedInstitution

/**
 * The Institutions screen's body: a progress indicator until the institutions load, an offer to
 * link one when none are linked, then the list. Both the offer and the list say so when the last
 * refresh failed.
 *
 * @param data What the body shows.
 * @param isLinkEnabled Whether the user can start linking; the empty state's button is disabled
 * otherwise.
 * @param onLinkInstitution Called when the user taps "Link an institution".
 * @param onDisconnect Called with an institution when the user chooses to disconnect it.
 * @param onAccountClick Called with an account's ID when the user taps that account.
 */
@Composable
fun InstitutionsContent(
    data: InstitutionsContentData,
    isLinkEnabled: Boolean,
    onLinkInstitution: () -> Unit,
    onDisconnect: (LinkedInstitution) -> Unit,
    onAccountClick: (String) -> Unit,
) {
    when (data) {
        InstitutionsContentData.Loading -> LoadingState()
        is InstitutionsContentData.Empty -> {
            EmptyState(
                isLinkEnabled = isLinkEnabled,
                isRefreshFailed = data.isRefreshFailed,
                onLinkInstitution = onLinkInstitution,
            )
        }
        is InstitutionsContentData.Loaded -> {
            InstitutionsList(
                items = data.items,
                onDisconnect = onDisconnect,
                onAccountClick = onAccountClick,
            )
        }
    }
}

/**
 * What an [InstitutionsContent] shows.
 */
sealed interface InstitutionsContentData {

    /**
     * No institutions are linked.
     *
     * @property isRefreshFailed Whether the last refresh failed, so there may be institutions it
     *   couldn't load.
     */
    data class Empty(
        val isRefreshFailed: Boolean,
    ) : InstitutionsContentData

    /**
     * At least one institution is linked.
     *
     * @property items The list, top to bottom.
     */
    data class Loaded(
        val items: List<InstitutionsListItem>,
    ) : InstitutionsContentData

    /**
     * The first list of institutions hasn't loaded yet.
     */
    data object Loading : InstitutionsContentData
}

/**
 * Shown when no institutions are linked; offers linking one. Scrollable so pull to refresh
 * still works on it.
 *
 * @param isLinkEnabled Whether the user can start linking; the button is disabled otherwise.
 * @param isRefreshFailed Whether to say above the offer that the last refresh failed.
 * @param onLinkInstitution Called when the user taps "Link an institution".
 */
@Composable
private fun EmptyState(
    isLinkEnabled: Boolean,
    isRefreshFailed: Boolean,
    onLinkInstitution: () -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        if (isRefreshFailed) {
            Text(
                text = REFRESH_FAILED_MESSAGE,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
        }
        Text(
            text = "No linked institutions yet",
            style = MaterialTheme.typography.titleMedium,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Link a bank or card to see your accounts and balances.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onLinkInstitution,
            enabled = isLinkEnabled,
        ) {
            Text("Link an institution")
        }
    }
}

/**
 * Centered progress indicator shown until the first list of institutions loads.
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
