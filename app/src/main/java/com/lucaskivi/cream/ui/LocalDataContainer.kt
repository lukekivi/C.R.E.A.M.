package com.lucaskivi.cream.ui

import androidx.compose.runtime.compositionLocalOf
import com.lucaskivi.cream.data.di.DataContainer

/**
 * [androidx.compose.runtime.CompositionLocal] that provides [DataContainer] to the composition.
 *
 * Must be provided at the root of the composition tree via [androidx.compose.runtime.CompositionLocalProvider].
 */
val LocalDataContainer = compositionLocalOf<DataContainer> {
    error("No DataContainer provided")
}
