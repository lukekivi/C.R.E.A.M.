package com.lucaskivi.cream.core.institution.model

/**
 * A linked institution with its financial accounts and its transaction sync state.
 *
 * @param accounts All financial accounts belonging to [institution].
 * @param institution The linked institution.
 * @param syncState The transaction sync state of [institution].
 */
data class InstitutionWithSyncState(
    val accounts: List<FinancialAccount>,
    val institution: LinkedInstitution,
    val syncState: TransactionSyncState,
)
