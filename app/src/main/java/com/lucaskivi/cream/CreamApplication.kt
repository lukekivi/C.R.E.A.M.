package com.lucaskivi.cream

import android.app.Application
import com.lucaskivi.cream.data.di.DataContainer
import com.lucaskivi.cream.data.di.DataContainerProvider

/**
 * Application subclass that holds the app-scoped [DataContainer].
 *
 * Implements [DataContainerProvider] so that [MainActivity] can retrieve the container and
 * provide it to the composition through [com.lucaskivi.cream.ui.LocalDataContainer].
 */
class CreamApplication : Application(), DataContainerProvider {
    override lateinit var dataContainer: DataContainer

    override fun onCreate() {
        super.onCreate()
        dataContainer = DataContainer(this)
        dataContainer.coldStartRepository.start()
    }
}
