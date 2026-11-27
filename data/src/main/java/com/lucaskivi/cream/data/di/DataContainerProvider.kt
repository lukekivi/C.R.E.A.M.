package com.lucaskivi.cream.data.di

/**
 * Implemented by the [android.app.Application] class to expose [DataContainer] app-wide.
 */
interface DataContainerProvider {
    /**
     * The app-wide [DataContainer] singleton.
     */
    val dataContainer: DataContainer
}
