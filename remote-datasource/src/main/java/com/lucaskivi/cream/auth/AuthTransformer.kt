package com.lucaskivi.cream.auth

import com.google.firebase.auth.FirebaseUser
import com.lucaskivi.cream.model.User

/**
 * Converts Firebase Auth users into domain models.
 */
internal class AuthTransformer {

    /**
     * Converts a [FirebaseUser] into the cross-module [User].
     *
     * @param firebaseUser The user Firebase Auth returned.
     */
    fun toUser(
        firebaseUser: FirebaseUser,
    ): User =
        User(
            displayName = firebaseUser.displayName,
            email = firebaseUser.email,
            uid = firebaseUser.uid,
        )
}
