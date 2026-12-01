package com.lucaskivi.cream.data.model

/**
 * Domain representation of a signed-in user, owned by the data layer.
 *
 * @property displayName The user's display name, or null if not set.
 * @property email The user's email address, or null if not set.
 * @property uid Stable Firebase user ID.
 */
data class User(
    val displayName: String?,
    val email: String?,
    val uid: String,
)
