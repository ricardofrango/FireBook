package com.ricardofrango.firebook.presentation.account

import com.ricardofrango.firebook.auth.domain.AuthUser
import com.ricardofrango.firebook.config.Environment
import com.ricardofrango.firebook.presentation.theme.ThemeChoice

/**
 * State of "A minha conta".
 *
 * @property user Who is signed in: the header (name, email, profiles). Null until loaded.
 * @property showsOfflineData The user holds a technician profile, so "Dados offline" is shown (where the platform has
 * offline data: Android).
 * @property pendingMine The signed-in technician's changes waiting on the device ("Dados offline").
 * @property othersWaiting Changes of another technician wait on the device too (never counted in [pendingMine]).
 * @property online False while the last sync pass could not reach the server (Android; always true elsewhere).
 * @property theme "Aparência", as chosen on this device.
 * @property version The app's version for "Sobre"; empty when unknown.
 * @property environment The build's environment for "Sobre".
 */
data class AccountUiState(
    val user: AuthUser? = null,
    val signature: SignatureUiState = SignatureUiState(),
    val showsOfflineData: Boolean = false,
    val pendingMine: Int = 0,
    val othersWaiting: Boolean = false,
    val online: Boolean = true,
    val theme: ThemeChoice = ThemeChoice.SYSTEM,
    val version: String = "",
    val environment: Environment = Environment.DEV,
)

/**
 * "Assinatura": the user's saved signature, used on every maintenance they conclude.
 *
 * @property saved The saved signature (SVG path data, 600×200 box), as kept with the session; null when none.
 * @property draft The signature just drawn: being saved, or not saved because of [error] (sent again by a retry).
 * Blank otherwise.
 * @property justSaved The drawing was saved and is now [saved].
 * @property pendingMine The signed-in technician's changes waiting on the device ("Dados offline").
 * @property othersWaiting Changes of another technician wait on the device too (never counted in [pendingMine]).
 * @property online False while the device is known to have no connection: saving needs one.
 */
data class SignatureUiState(
    val saved: String? = null,
    val draft: String = "",
    val saving: Boolean = false,
    val justSaved: Boolean = false,
    val error: SignatureError? = null,
    val online: Boolean = true,
) {
    /** "Assinar" / "Assinar novamente" opens the pad: not while saving, nor with no connection. */
    val canSign: Boolean get() = !saving && online
}

enum class SignatureError {
    /** Saving needs a connection. The drawing is kept for a retry. */
    NO_CONNECTION,

    /** The server refused the drawing as too complex: it must be drawn again. */
    TOO_LONG,
    UNEXPECTED,
}
