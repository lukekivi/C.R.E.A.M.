package com.lucaskivi.cream.data.di

import android.content.Context
import com.lucaskivi.cream.core.CreamDispatchers
import com.lucaskivi.cream.data.repository.auth.AuthRepository
import com.lucaskivi.cream.data.repository.auth.AuthRepositoryImpl
import com.lucaskivi.cream.data.repository.auth.AuthRepositoryTransformer
import com.lucaskivi.cream.data.repository.coldstart.ColdStartRepository
import com.lucaskivi.cream.data.repository.coldstart.ColdStartRepositoryImpl
import com.lucaskivi.cream.data.repository.institution.InstitutionRepository
import com.lucaskivi.cream.data.repository.institution.InstitutionRepositoryImpl
import com.lucaskivi.cream.data.repository.institution.InstitutionRepositoryTransformer
import com.lucaskivi.cream.local.LocalDataSourceContainer
import com.lucaskivi.cream.local.localDataSourceContainer
import com.lucaskivi.cream.remote.RemoteDataSourceContainer
import com.lucaskivi.cream.remote.remoteDataSourceContainer

/**
 * Manual dependency injection container for the data layer.
 *
 * Builds each datasource module's container once and wires its datasources into repositories.
 * Held as a singleton on [DataContainerProvider] (i.e. the Application class).
 *
 * @param context Application context passed to datasources that require it.
 */
class DataContainer(
    context: Context,
) {
    /**
     * The dispatchers shared by every repository.
     */
    private val dispatchers = CreamDispatchers()

    /**
     * The app's on-device datasources, shared by every repository that needs one.
     */
    private val localDataSourceContainer: LocalDataSourceContainer =
        localDataSourceContainer(context)

    /**
     * The app's remote datasources, shared by every repository that needs one.
     */
    private val remoteDataSourceContainer: RemoteDataSourceContainer =
        remoteDataSourceContainer()

    /**
     * Singleton [InstitutionRepository] for the app.
     */
    val institutionRepository: InstitutionRepository =
        InstitutionRepositoryImpl(
            dispatchers = dispatchers,
            localDataSource = localDataSourceContainer.institution,
            remoteDataSource = remoteDataSourceContainer.institution,
            transformer = InstitutionRepositoryTransformer(),
        )

    /**
     * Singleton [AuthRepository] for the app.
     */
    val authRepository: AuthRepository =
        AuthRepositoryImpl(
            authDataSource = remoteDataSourceContainer.auth,
            institutionRepository = institutionRepository,
            transformer = AuthRepositoryTransformer(),
        )

    /**
     * Singleton [ColdStartRepository] for the app.
     */
    val coldStartRepository: ColdStartRepository =
        ColdStartRepositoryImpl(
            authRepository = authRepository,
            institutionRepository = institutionRepository,
        )
}
