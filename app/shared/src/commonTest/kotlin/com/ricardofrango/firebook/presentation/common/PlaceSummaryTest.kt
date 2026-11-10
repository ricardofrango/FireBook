package com.ricardofrango.firebook.presentation.common

import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceSummaryTest {

    @Test
    fun numbersGetTheirWord_typedTextStays() {
        assertEquals("Armazém A · Bloco 2 · Piso 0 · Zona de cargas", placeSummary("Armazém A", "2", "0", "Zona de cargas"))
        assertEquals("Piso -1", placeSummary(null, null, "-1", null))
        assertEquals("Rés-do-chão · Cozinha", placeSummary(null, null, "Rés-do-chão", "Cozinha"))
        assertEquals("", placeSummary(null, null, null, null))
    }
}
