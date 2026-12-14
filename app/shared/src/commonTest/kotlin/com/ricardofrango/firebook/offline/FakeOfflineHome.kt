package com.ricardofrango.firebook.offline

import kotlin.time.Instant

class FakeOfflineHomeSource(var home: OfflineHome?) : OfflineHomeSource {
    override suspend fun load(): OfflineHome? = home
}

fun testOfflineHome(vararg installations: OfflineHomeInstallation = arrayOf(testOfflineInstallation("i1"))) = OfflineHome(
    downloadedAt = Instant.parse("2026-12-14T08:00:00Z"),
    installations = installations.toList(),
)

fun testOfflineInstallation(id: String, visitState: OfflineVisitState = OfflineVisitState.NOT_STARTED) = OfflineHomeInstallation(
    id = id,
    installationName = "Instalação $id",
    customerName = "Cliente",
    visitState = visitState,
)
