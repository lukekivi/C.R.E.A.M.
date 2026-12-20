package com.lucaskivi.cream.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.lucaskivi.cream.core.NetworkResult
import com.lucaskivi.cream.core.catching
import com.lucaskivi.cream.model.User
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await

/**
 * Firebase Auth implementation of [AuthDataSource].
 *
 * @param firebaseAuth Underlying Firebase Auth instance.
 * @param transformer Converts Firebase Auth users into domain models.
 */
class AuthDataSourceImpl internal constructor(
    private val firebaseAuth: FirebaseAuth,
    private val transformer: AuthTransformer,
) : AuthDataSource {

    override val authStateFlow: Flow<User?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser?.let { transformer.toUser(it) })
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override val currentUser: User?
        get() = firebaseAuth.currentUser?.let { transformer.toUser(it) }

    override suspend fun createUserWithEmail(
        email: String,
        password: String,
    ): NetworkResult<User> =
        catching {
            val firebaseUser = firebaseAuth
                .createUserWithEmailAndPassword(
                    email,
                    password,
                )
                .await()
                .user!!
            transformer.toUser(firebaseUser)
        }

    override suspend fun signInWithEmail(
        email: String,
        password: String,
    ): NetworkResult<User> =
        catching {
            val firebaseUser = firebaseAuth
                .signInWithEmailAndPassword(
                    email,
                    password,
                )
                .await()
                .user!!
            transformer.toUser(firebaseUser)
        }

    override suspend fun signInWithGoogle(
        idToken: String,
    ): NetworkResult<User> =
        catching {
            val credential = GoogleAuthProvider.getCredential(
                idToken,
                null,
            )
            val firebaseUser = firebaseAuth
                .signInWithCredential(credential)
                .await()
                .user!!
            transformer.toUser(firebaseUser)
        }

    override fun signOut() =
        firebaseAuth.signOut()
}

