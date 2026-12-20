package com.lucaskivi.cream.data.repository.auth

import com.lucaskivi.cream.data.model.User

/**
 * Converts datasource auth models into the data-layer domain models [AuthRepository] exposes.
 */
internal class AuthRepositoryTransformer {

    /**
     * Converts a datasource [User][com.lucaskivi.cream.model.User] into the data-layer [User].
     *
     * @param user The user the datasource returned.
     */
    fun toUser(
        user: com.lucaskivi.cream.model.User,
    ): User =
        User(
            displayName = user.displayName,
            email = user.email,
            uid = user.uid,
        )
}
