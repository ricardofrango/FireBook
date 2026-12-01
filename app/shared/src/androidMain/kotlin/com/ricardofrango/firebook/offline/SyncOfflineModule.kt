package com.ricardofrango.firebook.offline

import com.ricardofrango.firebook.presentation.offline.SyncViewModel
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/**
 * Binding for the sync chip and screens. Needs the [SyncEngine] and the [OfflineVisitStore]. Not loaded at this
 * commit: Task 10's `offlineModule(context)` includes it, and until then the Android screens cannot resolve their
 * view model.
 */
val syncOfflineModule: Module = module {
    viewModel { SyncViewModel(get(), get()) }
}
