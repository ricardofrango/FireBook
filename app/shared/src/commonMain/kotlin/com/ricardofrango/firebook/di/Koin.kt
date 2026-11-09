package com.ricardofrango.firebook.di

import com.ricardofrango.firebook.auth.data.AuthRepositoryImpl
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.TokenStorage
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUseCase
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.presentation.app.AppViewModel
import com.ricardofrango.firebook.presentation.home.HomeViewModel
import com.ricardofrango.firebook.presentation.login.LoginViewModel
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

private val dataModule = module {
    single { SessionStore(get()) }
    single { AppSession() }
    single { createHttpClient(get(), get(), get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get(), get()) }
}

private val useCaseModule = module {
    factory { LoginUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { GetCurrentUserUseCase(get()) }
    factory { ObserveSignedInUseCase(get()) }
}

private val viewModelModule = module {
    viewModel { AppViewModel(get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { HomeViewModel(get(), get()) }
}

/**
 * Starts dependency injection. Each platform entry point calls it once, before showing [com.ricardofrango.firebook.App],
 * with its build configuration and its secure [tokenStorage]. Later calls do nothing.
 */
fun initKoin(config: AppConfig, tokenStorage: TokenStorage) {
    if (KoinPlatformTools.defaultContext().getOrNull() != null) return
    val platformModule: Module = module {
        single { config }
        single { tokenStorage }
    }
    startKoin {
        modules(platformModule, dataModule, useCaseModule, viewModelModule)
    }
}
