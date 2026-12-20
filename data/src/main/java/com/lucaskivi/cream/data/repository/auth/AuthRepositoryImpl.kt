package com.lucaskivi.cream.data.repository.auth

import com.lucaskivi.cream.auth.AuthDataSource
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.map
import com.lucaskivi.cream.core.onSuccess
import com.lucaskivi.cream.data.model.User
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Production implementation of [AuthRepository].
 *
 * @param authDataSource Underlying Firebase auth datasource.
 * @param institutionRepository Repository whose institutions are refreshed on sign-in.
 * @param transformer Converts datasource users into the [User]s this repository returns.
 */
class AuthRepositoryImpl internal constructor(
    private val authDataSource: AuthDataSource,
    private val institutionRepository: InstitutionRepository,
    private val transformer: AuthRepositoryTransformer,
) : AuthRepository {

    override val authStateFlow: Flow<User?> = authDataSource.authStateFlow.map { it?.let(transformer::toUser) }

    override val currentUser: User?
        get() = authDataSource.currentUser?.let(transformer::toUser)

    override suspend fun createUserWithEmail(
        email: String,
        password: String,
    ): NetworkResult<User> =
        authDataSource
            .createUserWithEmail(
                email = email,
                password = password,
            )
            .map(transformer::toUser)

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): NetworkResult<User> =
        authDataSource
            .signInWithEmail(
                email = email,
                password = password,
            )
            .map(transformer::toUser)
            .onSuccess { institutionRepository.refreshInstitutionsAsync() }

    override suspend fun signInWithGoogle(
        idToken: String,
    ): NetworkResult<User> =
        authDataSource
            .signInWithGoogle(idToken)
            .map(transformer::toUser)
            .onSuccess { institutionRepository.refreshInstitutionsAsync() }

    override fun signOut() =
        authDataSource.signOut()
}
