package com.lucaskivi.cream.screens.home

/**
 * The consumer-scoped dependencies of the home screen.
 *
 * @property uiTransformer Converts the signed-in user into what the screen shows.
 */
class HomeContainer(
    val uiTransformer: HomeUiTransformer = HomeUiTransformer(),
)
