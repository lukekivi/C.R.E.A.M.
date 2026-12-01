package com.lucaskivi.cream.core.institution.model

/**
 * A linked institution together with all the financial accounts that belong to it.
 *
 * @param accounts All financial accounts belonging to [institution].
 * @param institution The linked institution.
 */
data class LinkedInstitutionWithAccounts(
    val accounts: List<FinancialAccount>,
    val institution: LinkedInstitution,
)
