package com.lucaskivi.cream.local

import android.content.Context
import com.lucaskivi.cream.institution.InstitutionLocalDataSource

/**
 * The on-device datasources for the app. Build one per process with [localDataSourceContainer] and
 * share its datasources with every consumer.
 */
interface LocalDataSourceContainer {
    /**
     * Cached institutions, accounts, and transactions.
     */
    val institution: InstitutionLocalDataSource
}

/**
 * Creates the [LocalDataSourceContainer] backed by on-device storage.
 *
 * @param context Application context used to open storage.
 */
fun localDataSourceContainer(
    context: Context,
): LocalDataSourceContainer =
    LocalDataSourceContainerImpl(context)
