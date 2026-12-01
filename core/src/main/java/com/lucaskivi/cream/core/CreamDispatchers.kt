package com.lucaskivi.cream.core

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * The dispatchers a class runs its coroutines on. Injected rather than referenced directly, so
 * tests can swap in test dispatchers.
 *
 * @property default For CPU-bound work, and for work that outlives the screen that started it.
 * @property io For blocking I/O.
 * @property main For work that touches the UI.
 */
data class CreamDispatchers(
    val default: CoroutineDispatcher = Dispatchers.Default,
    val io: CoroutineDispatcher = Dispatchers.IO,
    val main: CoroutineDispatcher = Dispatchers.Main,
)
