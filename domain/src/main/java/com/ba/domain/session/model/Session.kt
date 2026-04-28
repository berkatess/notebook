package com.ba.domain.session.model

sealed interface Session {
    data object Guest : Session
    data class User(val uid: String) : Session
}

