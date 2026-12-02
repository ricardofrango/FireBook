package com.ricardofrango.firebook.credentials

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class PasswordSaveRequestsTest {

    private val queue = PasswordSaveRequests()

    @Test
    fun offer_isDeliveredOnce() = runTest {
        queue.offer(" ana@example.com ", "my-new-password")

        assertEquals(PasswordSaveRequest("ana@example.com", "my-new-password"), queue.requests.first())
        assertNull(withTimeoutOrNull(100) { queue.requests.first() })
    }

    @Test
    fun offer_keepsOnlyTheLatestUnread() = runTest {
        queue.offer("ana@example.com", "temporary-password")
        queue.offer("ana@example.com", "my-new-password")

        assertEquals("my-new-password", queue.requests.first().password)
    }

    @Test
    fun offer_ignoresBlankEmailOrEmptyPassword() = runTest {
        queue.offer("  ", "my-new-password")
        queue.offer("ana@example.com", "")

        assertNull(withTimeoutOrNull(100) { queue.requests.first() })
    }

    @Test
    fun request_hidesItsContentInText() {
        assertEquals("PasswordSaveRequest(***)", PasswordSaveRequest("ana@example.com", "secret").toString())
    }
}
