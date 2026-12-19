package com.lucaskivi.cream.core.institution.model

/**
 * Where the linked institutions stand: being fetched, fetched, or failed to fetch. Every state
 * carries the institutions known so far, which may be none.
 */
sealed interface InstitutionsLoadState {

    /**
     * Every linked institution known so far, each with its accounts and transaction sync state.
     */
    val institutions: List<InstitutionWithSyncState>

    /**
     * The last fetch failed, and none is running.
     *
     * @param cause Why the fetch failed.
     * @param institutions The institutions known from before the failed fetch.
     */
    data class Failed(
        val cause: Throwable,
        override val institutions: List<InstitutionWithSyncState>,
    ) : InstitutionsLoadState

    /**
     * No fetch is running, and the last one didn't fail.
     *
     * @param institutions The institutions known so far.
     */
    data class Loaded(
        override val institutions: List<InstitutionWithSyncState>,
    ) : InstitutionsLoadState

    /**
     * A fetch is running.
     *
     * @param institutions The institutions known so far, shown until the fetch finishes.
     */
    data class Loading(
        override val institutions: List<InstitutionWithSyncState>,
    ) : InstitutionsLoadState
}
