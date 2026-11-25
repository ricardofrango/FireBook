package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock

/**
 * Bindings for "Preparar para sair". Needs the authenticated `HttpClient`, the [OfflineVisitStore] and, optionally, a
 * [Clock] (the system clock is used here). Not loaded at this commit: Task 10's `offlineModule(context)` includes it. Until then nothing registers it.
 */
val prepareOfflineModule: Module = module {
    factory { DownloadOfflinePackageUseCase(get(), get()) }
    viewModel { PrepareViewModel(get(), get(), Clock.System) }
}
