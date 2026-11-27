package com.lucaskivi.cream.screens.home

/**
 * The consumer-scoped dependencies of the home screen. Built by [HomeViewModel.factory], so it
 * lives as long as the [HomeViewModel] it builds.
 */
class HomeContainer {
    /**
     * Converts the signed-in user into what the screen shows.
     */
    val uiTransformer = HomeUiTransformer()
}
