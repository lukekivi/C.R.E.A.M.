package com.lucaskivi.cream.data.repository.coldstart

/**
 * Home for work that must run once when the app starts.
 */
interface ColdStartRepository {

    /**
     * Runs the app's cold-start work. Call once, when the app starts.
     */
    fun start()
}
