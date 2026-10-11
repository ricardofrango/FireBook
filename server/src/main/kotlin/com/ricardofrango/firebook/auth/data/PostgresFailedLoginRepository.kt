package com.ricardofrango.firebook.auth.data

import com.ricardofrango.firebook.auth.domain.FailedLoginRepository
import com.ricardofrango.firebook.database.toUtc
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.time.Instant

class PostgresFailedLoginRepository(private val database: Database) : FailedLoginRepository {

    override fun record(email: String, at: Instant) {
        transaction(database) {
            FailedLoginsTable.insert {
                it[FailedLoginsTable.email] = email
                it[attemptedAt] = at.toUtc()
            }
        }
    }

    override fun countSince(email: String, since: Instant): Int = transaction(database) {
        FailedLoginsTable.selectAll()
            .where { (FailedLoginsTable.email eq email) and (FailedLoginsTable.attemptedAt greater since.toUtc()) }
            .count()
            .toInt()
    }

    override fun clear(email: String) {
        transaction(database) {
            FailedLoginsTable.deleteWhere { FailedLoginsTable.email eq email }
        }
    }
}
