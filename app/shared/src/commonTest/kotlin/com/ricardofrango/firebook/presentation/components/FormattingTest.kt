package com.ricardofrango.firebook.presentation.components

import com.ricardofrango.firebook.presentation.userform.groupForReading
import kotlin.test.Test
import kotlin.test.assertEquals

class FormattingTest {

    @Test
    fun initials_takeFirstAndLastWord() {
        assertEquals("AM", initials("Ana Mendes"))
        assertEquals("AM", initials("  ana maria   mendes "))
        assertEquals("B", initials("bruno"))
        assertEquals("", initials("   "))
    }

    @Test
    fun temporaryPassword_isGroupedByFour() {
        assertEquals("Kd7W q2Lm 9Vt4 Rz8B", groupForReading("Kd7Wq2Lm9Vt4Rz8B"))
        assertEquals("abcd ef", groupForReading("abcdef"))
    }
}
