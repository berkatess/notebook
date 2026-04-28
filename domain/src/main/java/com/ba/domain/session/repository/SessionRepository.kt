package com.ba.domain.session.repository

import com.ba.domain.session.model.Session
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    val session: Flow<Session>
    fun currentSession(): Session
}

