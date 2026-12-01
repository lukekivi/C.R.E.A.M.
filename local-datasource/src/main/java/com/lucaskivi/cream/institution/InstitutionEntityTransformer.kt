package com.lucaskivi.cream.institution

import com.lucaskivi.cream.core.institution.model.FinancialAccount
import com.lucaskivi.cream.core.institution.model.FinancialAccountType
import com.lucaskivi.cream.core.institution.model.LinkedInstitution
import com.lucaskivi.cream.core.institution.model.LinkedInstitutionWithAccounts
import com.lucaskivi.cream.core.institution.model.Transaction

/**
 * Converts between institution domain models and their database entities.
 */
internal class InstitutionEntityTransformer {

    /**
     * Converts an account row into a [FinancialAccount]. Unknown [FinancialAccountEntity.type]
     * values fall back to [FinancialAccountType.OTHER].
     *
     * @param entity The account row.
     */
    fun toFinancialAccount(
        entity: FinancialAccountEntity,
    ): FinancialAccount {
        val accountType = try {
            FinancialAccountType.valueOf(entity.type)
        } catch (_: IllegalArgumentException) {
            FinancialAccountType.OTHER
        }
        return FinancialAccount(
            accountId = entity.accountId,
            balanceAvailable = entity.balanceAvailable,
            balanceCurrent = entity.balanceCurrent,
            displayName = entity.displayName,
            isoCurrencyCode = entity.isoCurrencyCode,
            itemId = entity.itemId,
            mask = entity.mask,
            subtype = entity.subtype,
            type = accountType,
        )
    }

    /**
     * Converts a [FinancialAccount] into its database row, storing [FinancialAccount.type] as its
     * enum name.
     *
     * @param account The account to convert.
     */
    fun toFinancialAccountEntity(
        account: FinancialAccount,
    ): FinancialAccountEntity =
        FinancialAccountEntity(
            accountId = account.accountId,
            balanceAvailable = account.balanceAvailable,
            balanceCurrent = account.balanceCurrent,
            displayName = account.displayName,
            isoCurrencyCode = account.isoCurrencyCode,
            itemId = account.itemId,
            mask = account.mask,
            subtype = account.subtype,
            type = account.type.name,
        )

    /**
     * Converts an institution row into a [LinkedInstitution].
     *
     * @param entity The institution row.
     */
    private fun toLinkedInstitution(
        entity: LinkedInstitutionEntity,
    ): LinkedInstitution =
        LinkedInstitution(
            institutionId = entity.institutionId,
            institutionName = entity.institutionName,
            itemId = entity.itemId,
        )

    /**
     * Converts a [LinkedInstitution] into a new database row with a null transaction cursor.
     * Only suitable for initial inserts; it would overwrite a stored cursor.
     *
     * @param institution The institution to convert.
     */
    fun toLinkedInstitutionEntity(
        institution: LinkedInstitution,
    ): LinkedInstitutionEntity =
        LinkedInstitutionEntity(
            institutionId = institution.institutionId,
            institutionName = institution.institutionName,
            itemId = institution.itemId,
            transactionCursor = null,
        )

    /**
     * Converts an institution row and its account rows into a [LinkedInstitutionWithAccounts].
     *
     * @param entity The institution row paired with its account rows.
     */
    fun toLinkedInstitutionWithAccounts(
        entity: InstitutionWithAccountsEntity,
    ): LinkedInstitutionWithAccounts =
        LinkedInstitutionWithAccounts(
            accounts = entity.accounts.map { toFinancialAccount(it) },
            institution = toLinkedInstitution(entity.institution),
        )

    /**
     * Converts a transaction row into a [Transaction].
     *
     * @param entity The transaction row.
     */
    fun toTransaction(
        entity: TransactionEntity,
    ): Transaction =
        Transaction(
            accountId = entity.accountId,
            amount = entity.amount,
            category = entity.category,
            date = entity.date,
            isoCurrencyCode = entity.isoCurrencyCode,
            merchantName = entity.merchantName,
            name = entity.name,
            pending = entity.pending,
            transactionId = entity.transactionId,
        )

    /**
     * Converts a [Transaction] into its database row.
     *
     * @param transaction The transaction to convert.
     */
    fun toTransactionEntity(
        transaction: Transaction,
    ): TransactionEntity =
        TransactionEntity(
            accountId = transaction.accountId,
            amount = transaction.amount,
            category = transaction.category,
            date = transaction.date,
            isoCurrencyCode = transaction.isoCurrencyCode,
            merchantName = transaction.merchantName,
            name = transaction.name,
            pending = transaction.pending,
            transactionId = transaction.transactionId,
        )
}
