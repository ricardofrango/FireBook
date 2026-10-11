package com.ricardofrango.firebook.database

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneOffset

// TIMESTAMPTZ columns are mapped as OffsetDateTime; the domain uses Instant, always stored in UTC.

fun Instant.toUtc(): OffsetDateTime = OffsetDateTime.ofInstant(this, ZoneOffset.UTC)
