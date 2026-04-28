package com.ba.data.session

import com.ba.domain.session.model.Session
import com.ba.domain.session.repository.SessionRepository
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val firebaseAuth: FirebaseAuth
) : SessionRepository {

    override val session: Flow<Session> = callbackFlow {
        trySend(firebaseAuth.currentUser.toSession())

        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser.toSession())
        }

        firebaseAuth.addAuthStateListener(listener)
        awaitClose { firebaseAuth.removeAuthStateListener(listener) }
    }

    override fun currentSession(): Session = firebaseAuth.currentUser.toSession()

    private fun com.google.firebase.auth.FirebaseUser?.toSession(): Session {
        val user = this ?: return Session.Guest
        if (user.isAnonymous) return Session.Guest
        return Session.User(uid = user.uid)
    }
}

