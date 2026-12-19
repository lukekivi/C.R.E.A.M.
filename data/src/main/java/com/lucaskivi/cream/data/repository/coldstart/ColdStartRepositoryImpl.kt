package com.lucaskivi.cream.data.repository.coldstart

import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository

/**
 * Production implementation of [ColdStartRepository].
 *
 * @param authRepository Repository for the signed-in user.
 * @param institutionRepository Repository for the linked institutions.
 */
class ColdStartRepositoryImpl(
    private val authRepository: AuthRepository,
    private val institutionRepository: InstitutionRepository,
) : ColdStartRepository {

    override fun start() {
        if (authRepository.currentUser != null) {
            institutionRepository.refreshInstitutionsAsync()
        }
    }
}
