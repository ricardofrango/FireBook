package com.ricardofrango.firebook.network

import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class AppSessionTest {

    @Test
    fun id_isARandomUuid() {
        val uuid = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
        val first = AppSession().id
        val second = AppSession().id

        assertTrue(uuid.matches(first), first)
        assertTrue(uuid.matches(second), second)
        assertNotEquals(first, second)
    }
}
