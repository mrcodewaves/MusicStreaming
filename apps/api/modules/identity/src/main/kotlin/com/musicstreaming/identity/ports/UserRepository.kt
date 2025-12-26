package com.musicstreaming.identity.ports

import com.musicstreaming.identity.User
import com.musicstreaming.identity.UserId

interface UserRepository {
    fun insert(user: User)

    fun findById(id: UserId): User?

    fun findByEmail(email: String): User?
}
