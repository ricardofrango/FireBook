package com.ricardofrango.firebook.offline

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import com.ricardofrango.firebook.offline.db.FireBookDatabase
import kotlin.test.Test
import kotlin.test.assertEquals

class OfflineDatabaseTest {

    @Test
    fun schema_creates_andOutboxKeepsInsertionOrder() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        FireBookDatabase.Schema.create(driver)
        val queries = FireBookDatabase(driver).offlineQueries

        listOf("first", "second", "third").forEach { visitId ->
            queries.insertOutbox(
                visit_id = visitId,
                kind = "SAVE",
                method = "PUT",
                path = "/visits/$visitId",
                body = null,
                if_match = null,
                created_at = "2026-11-25T10:00:00Z",
            )
        }

        val pending = queries.pendingOutbox().executeAsList()
        assertEquals(listOf("first", "second", "third"), pending.map { it.visit_id })
        assertEquals(pending.map { it.seq }.sorted(), pending.map { it.seq })
    }
}
