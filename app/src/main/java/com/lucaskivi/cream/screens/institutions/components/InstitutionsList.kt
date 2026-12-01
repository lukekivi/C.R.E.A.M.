package com.lucaskivi.cream.screens.institutions.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lucaskivi.cream.core.institution.model.LinkedInstitution

/**
 * The Institutions screen's list, each entry shown by its own composable.
 *
 * @param items The entries, top to bottom.
 * @param onDisconnect Called with an institution when the user chooses to disconnect it.
 * @param onAccountClick Called with an account's ID when the user taps that account.
 */
@Composable
fun InstitutionsList(
    items: List<InstitutionsListItem>,
    onDisconnect: (LinkedInstitution) -> Unit,
    onAccountClick: (String) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(bottom = 88.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(
            items = items,
            key = { item -> item.key },
        ) { item ->
            when (item) {
                is InstitutionsListItem.Header -> {
                    InstitutionHeader(
                        data = item.data,
                        onDisconnect = { onDisconnect(item.data.institution) },
                    )
                }
                is InstitutionsListItem.Account -> {
                    AccountItem(
                        data = item.data,
                        onClick = { onAccountClick(item.data.accountId) },
                    )
                }
                is InstitutionsListItem.Divider -> HorizontalDivider()
            }
        }
    }
}

/**
 * One entry in an [InstitutionsList]. Each wraps what one composable shows.
 */
sealed interface InstitutionsListItem {

    /**
     * Stable identifier of the entry within the list.
     */
    val key: String

    /**
     * One of an institution's accounts.
     *
     * @property data What the account shows.
     */
    data class Account(
        val data: AccountItemData,
    ) : InstitutionsListItem {
        override val key: String = data.accountId
    }

    /**
     * The divider below an institution's accounts.
     *
     * @property key Stable identifier of the divider.
     */
    data class Divider(
        override val key: String,
    ) : InstitutionsListItem

    /**
     * An institution's header.
     *
     * @property data What the header shows.
     */
    data class Header(
        val data: InstitutionHeaderData,
    ) : InstitutionsListItem {
        override val key: String = data.itemId
    }
}

/**
 * One account: its name, masked number and type, and its current balance.
 *
 * @param data What the account shows.
 * @param onClick Called when the user taps the account.
 */
@Composable
private fun AccountItem(
    data: AccountItemData,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(
                horizontal = 16.dp,
                vertical = 8.dp,
            ),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = data.name,
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                text = data.details,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = data.balance,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

/**
 * What an [AccountItem] shows.
 *
 * @property accountId Stable identifier of the account.
 * @property balance Current balance in the account's currency, or "—" if unknown.
 * @property details Masked number and type (e.g. "•••• 1234 · Depository").
 * @property name Account name (e.g. "Total Checking").
 */
data class AccountItemData(
    val accountId: String,
    val balance: String,
    val details: String,
    val name: String,
)

/**
 * An institution's name and an overflow menu offering Disconnect.
 *
 * @param data What the header shows.
 * @param onDisconnect Called when the user chooses Disconnect.
 */
@Composable
private fun InstitutionHeader(
    data: InstitutionHeaderData,
    onDisconnect: () -> Unit,
) {
    var isMenuOpen by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = 16.dp,
                top = 16.dp,
                bottom = 4.dp,
            ),
    ) {
        Text(
            text = data.name,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        Box {
            IconButton(onClick = { isMenuOpen = true }) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "More options",
                )
            }
            DropdownMenu(
                expanded = isMenuOpen,
                onDismissRequest = { isMenuOpen = false },
            ) {
                DropdownMenuItem(
                    text = { Text("Disconnect") },
                    onClick = {
                        isMenuOpen = false
                        onDisconnect()
                    },
                )
            }
        }
    }
}

/**
 * What an [InstitutionHeader] shows.
 *
 * @property institution Payload handed back through `onDisconnect`; never read for display.
 * @property itemId Stable identifier of the institution.
 * @property name Name of the institution (e.g. "Chase").
 */
data class InstitutionHeaderData(
    val institution: LinkedInstitution,
    val itemId: String,
    val name: String,
)
