package com.lucaskivi.cream.data.repository.institution

import com.lucaskivi.cream.core.CreamDispatchers
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach

/**
 * Refreshes the linked institutions each time a user signs in, including when the app starts with
 * a saved session, so they load before any screen asks for them. A user who stays signed in isn't
 * refreshed again. Starts when constructed and runs as long as the app does.
 *
 * @param authRepository Source of the signed-in user.
 * @param dispatchers Dispatchers to watch for sign-ins on.
 * @param institutionRepository Repository whose institutions are refreshed.
 */
internal class InstitutionSignInRefresher(
    authRepository: AuthRepository,
    dispatchers: CreamDispatchers,
    institutionRepository: InstitutionRepository,
) {

    /**
     * Watches for sign-ins for as long as the app runs.
     */
    private val coroutineScope = CoroutineScope(SupervisorJob() + dispatchers.default)

    init {
        authRepository
            .authStateFlow
            .map { user -> user?.uid }
            .distinctUntilChanged()
            .filterNotNull()
            .onEach { institutionRepository.refreshInstitutions() }
            .launchIn(coroutineScope)
    }
}
