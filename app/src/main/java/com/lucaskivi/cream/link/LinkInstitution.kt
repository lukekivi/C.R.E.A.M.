package com.lucaskivi.cream.link

import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.lucaskivi.cream.link.model.InstitutionLinkResult
import com.plaid.link.OpenPlaidLink
import com.plaid.link.Plaid
import com.plaid.link.configuration.linkTokenConfiguration
import com.plaid.link.result.LinkError
import com.plaid.link.result.LinkExit
import com.plaid.link.result.LinkResult
import com.plaid.link.result.LinkSuccess

/**
 * Links an institution for a link token and returns the outcome as an [InstitutionLinkResult].
 */
class LinkInstitution : ActivityResultContract<String, InstitutionLinkResult>() {

    /**
     * Plaid's own contract, which starts Link for a session and reads back its raw result.
     */
    private val openPlaidLink = OpenPlaidLink()

    override fun createIntent(
        context: Context,
        input: String,
    ): Intent {
        // Plaid Link sessions are single-use, so each launch creates a new session.
        val configuration = linkTokenConfiguration { token = input }
        val session = Plaid.createPlaidLinkSession(
            context = context,
            configuration = configuration,
        )
        return openPlaidLink.createIntent(
            context = context,
            input = session,
        )
    }

    override fun parseResult(
        resultCode: Int,
        intent: Intent?,
    ): InstitutionLinkResult =
        openPlaidLink
            .parseResult(
                resultCode = resultCode,
                intent = intent,
            )
            .toInstitutionLinkResult()

    companion object {
        /**
         * Message used for an [InstitutionLinkResult.Error] when the link flow gives no usable
         * explanation.
         */
        internal const val FALLBACK_ERROR_MESSAGE = "Couldn't link the institution. Please try again."
    }
}

/**
 * Translates a [LinkError] into an [InstitutionLinkResult.Error], preferring the user-facing
 * message, then the developer-facing one, then [LinkInstitution.FALLBACK_ERROR_MESSAGE].
 * Blank messages are skipped.
 */
private fun LinkError.toInstitutionLinkError(): InstitutionLinkResult.Error {
    val message = this.displayMessage?.takeIf { it.isNotBlank() }
        ?: this.errorMessage.takeIf { it.isNotBlank() }
        ?: LinkInstitution.FALLBACK_ERROR_MESSAGE
    return InstitutionLinkResult.Error(message)
}

/**
 * Translates a Plaid [LinkResult] into an SDK-free [InstitutionLinkResult].
 *
 * A success without institution metadata is an [InstitutionLinkResult.Error], because linking
 * requires the institution's id and name. An exit without an error is a
 * [InstitutionLinkResult.Cancelled].
 */
internal fun LinkResult.toInstitutionLinkResult(): InstitutionLinkResult =
    when (this) {
        is LinkSuccess -> this.toInstitutionLinkResult()
        is LinkExit -> {
            this.error
                ?.toInstitutionLinkError()
                ?: InstitutionLinkResult.Cancelled
        }
    }

/**
 * Translates a [LinkSuccess] into an [InstitutionLinkResult.Success], or an
 * [InstitutionLinkResult.Error] when the institution is missing.
 */
private fun LinkSuccess.toInstitutionLinkResult(): InstitutionLinkResult {
    val institution = this.metadata.institution
    return if (institution == null) {
        InstitutionLinkResult.Error(LinkInstitution.FALLBACK_ERROR_MESSAGE)
    } else {
        InstitutionLinkResult.Success(
            institutionId = institution.id,
            institutionName = institution.name,
            publicToken = this.publicToken,
        )
    }
}
