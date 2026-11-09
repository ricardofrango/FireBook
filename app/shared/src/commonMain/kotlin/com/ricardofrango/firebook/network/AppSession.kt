package com.ricardofrango.firebook.network

import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * One run of the app. Its [id] is created when the app starts, kept only in memory, and sent on every
 * request as `X-Session-Id` (see `ApiHeaders`), so the server logs can show what this run did.
 *
 * It is not the sign-in session: logging in and out does not change it, and the server logs the
 * sign-in session separately.
 */
class AppSession @OptIn(ExperimentalUuidApi::class) constructor(val id: String = Uuid.random().toString())
