package com.musicstreaming.identity.persistence

import com.musicstreaming.identity.User
import com.musicstreaming.identity.UserId
import com.musicstreaming.identity.ports.UserRepository
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.ResultSet
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.UUID

@Repository
class JdbcUserRepository(
    private val jdbc: NamedParameterJdbcTemplate,
) : UserRepository {
    override fun insert(user: User) {
        jdbc.update(
            """
            insert into identity.users (id, email, password_hash, created_at)
            values (:id, :email, :passwordHash, :createdAt)
            """.trimIndent(),
            mapOf(
                "id" to user.id.value,
                "email" to user.email,
                "passwordHash" to user.passwordHash,
                "createdAt" to user.createdAt.atOffset(ZoneOffset.UTC),
            ),
        )
    }

    override fun findById(id: UserId): User? {
        val results =
            jdbc.query(
                """
                select id, email, password_hash, created_at
                from identity.users
                where id = :id
                """.trimIndent(),
                mapOf("id" to id.value),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    override fun findByEmail(email: String): User? {
        val results =
            jdbc.query(
                """
                select id, email, password_hash, created_at
                from identity.users
                where lower(email) = lower(:email)
                """.trimIndent(),
                mapOf("email" to email),
            ) { rs, _ -> map(rs) }

        return results.firstOrNull()
    }

    private fun map(rs: ResultSet): User {
        return User(
            id = UserId(UUID.fromString(rs.getString("id"))),
            email = rs.getString("email"),
            passwordHash = rs.getString("password_hash"),
            createdAt = rs.getObject("created_at", OffsetDateTime::class.java).toInstant(),
        )
    }
}
