package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.presentation.offline.PrepareViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import kotlin.time.Clock

/**
 * Bindings for "Preparar para sair". Needs the authenticated `HttpClient`, the [OfflineVisitStore] and, optionally, a
 * [Clock] (the system clock is used here). Included by `offlineModule(context)`.
 */
val prepareOfflineModule: Module = module {
    factory { DownloadOfflinePackageUseCase(get(), get()) }
    viewModel { PrepareViewModel(get(), get(), Clock.System) }
}
