package com.ricardofrango.firebook.credentials

/**
 * Whether a value that arrives in a login field all at once (more than one character) is a saved login the user
 * picked from the keyboard's suggestions. True on Android, iOS and desktop. False on the web: a keyboard suggestion
 * does not exist there, the browser's saved logins come through [PasswordSuggester], and a multi-character insert is
 * a paste or the browser's autofill, which must not skip the offer to save the password (FOUND-009).
 */
expect val wholeValueInputIsSavedLogin: Boolean

/**
 * True when text inserted into one login field ([inserted] more characters) should sign in at once as a saved login:
 * the platform treats whole-value input that way ([platformTakesWholeValueAsSavedLogin]), more than one character came
 * in, and the other field already has a value. Typing adds one character at a time, so it never matches.
 */
fun isSavedLoginInsertion(
    inserted: Int,
    otherFieldFilled: Boolean,
    platformTakesWholeValueAsSavedLogin: Boolean = wholeValueInputIsSavedLogin,
): Boolean = platformTakesWholeValueAsSavedLogin && inserted > 1 && otherFieldFilled
