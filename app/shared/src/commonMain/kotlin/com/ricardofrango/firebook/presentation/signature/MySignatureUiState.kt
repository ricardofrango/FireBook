package com.ricardofrango.firebook.presentation.signature

/**
 * State of "A minha assinatura".
 *
 * @property loading The saved signature is being loaded from the server.
 * @property loaded The server answered, so [saved] is known. Without it (no connection) the screen only offers a retry.
 * @property saved The saved signature as SVG path data (600×200 box), or null when none was saved yet.
 * @property draft The new signature drawn and not yet saved; blank when none.
 * @property saving The draft is being sent.
 * @property justSaved The draft was saved and now is the saved signature.
 */
data class MySignatureUiState(
    val loading: Boolean = true,
    val loaded: Boolean = false,
    val saved: String? = null,
    val draft: String = "",
    val saving: Boolean = false,
    val justSaved: Boolean = false,
    val error: MySignatureError? = null,
)

enum class MySignatureError {
    /** Saving the signature, and loading it, need a connection. */
    NO_CONNECTION,
    TOO_LONG,
    UNEXPECTED,
}
