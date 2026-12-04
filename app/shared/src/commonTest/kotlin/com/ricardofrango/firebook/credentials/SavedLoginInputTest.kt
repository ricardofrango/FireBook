package com.ricardofrango.firebook.credentials

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SavedLoginInputTest {

    @Test
    fun wholeValue_withTheOtherFieldFilled_isASavedLogin_whenThePlatformSuggestsThem() {
        assertTrue(isSavedLoginInsertion(inserted = 12, otherFieldFilled = true, platformTakesWholeValueAsSavedLogin = true))
    }

    @Test
    fun typing_oneCharacterAtATime_isNeverASavedLogin() {
        assertFalse(isSavedLoginInsertion(inserted = 1, otherFieldFilled = true, platformTakesWholeValueAsSavedLogin = true))
    }

    @Test
    fun wholeValue_withTheOtherFieldEmpty_isNotASavedLogin() {
        assertFalse(isSavedLoginInsertion(inserted = 12, otherFieldFilled = false, platformTakesWholeValueAsSavedLogin = true))
    }

    @Test
    fun paste_whereThePlatformHasNoKeyboardSuggestions_isNotASavedLogin() {
        // The web: a pasted password must wait for "Entrar" so the login is offered to the password manager
        assertFalse(isSavedLoginInsertion(inserted = 12, otherFieldFilled = true, platformTakesWholeValueAsSavedLogin = false))
    }
}
