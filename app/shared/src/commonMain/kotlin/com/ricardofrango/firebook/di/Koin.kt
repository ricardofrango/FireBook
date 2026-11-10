package com.ricardofrango.firebook.di

import com.ricardofrango.firebook.auth.data.AuthRepositoryImpl
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.auth.data.TokenStorage
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.GetCurrentUserUseCase
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUseCase
import com.ricardofrango.firebook.auth.domain.ObserveSignedInUserUseCase
import com.ricardofrango.firebook.config.AppConfig
import com.ricardofrango.firebook.customers.data.CustomersRepositoryImpl
import com.ricardofrango.firebook.customers.domain.CustomersRepository
import com.ricardofrango.firebook.customers.domain.GetCustomerUseCase
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.GetTechniciansUseCase
import com.ricardofrango.firebook.customers.domain.SaveCustomerUseCase
import com.ricardofrango.firebook.customers.domain.SaveInstallationUseCase
import com.ricardofrango.firebook.customers.domain.SearchCustomersUseCase
import com.ricardofrango.firebook.presentation.customer.CustomerDetailsViewModel
import com.ricardofrango.firebook.presentation.customerform.CustomerFormViewModel
import com.ricardofrango.firebook.presentation.customers.CustomersViewModel
import com.ricardofrango.firebook.presentation.installation.InstallationDetailsViewModel
import com.ricardofrango.firebook.presentation.installationform.InstallationFormViewModel
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.presentation.app.AppViewModel
import com.ricardofrango.firebook.presentation.changepassword.ChangePasswordViewModel
import com.ricardofrango.firebook.presentation.home.HomeViewModel
import com.ricardofrango.firebook.presentation.login.LoginViewModel
import com.ricardofrango.firebook.presentation.userform.UserFormViewModel
import com.ricardofrango.firebook.presentation.users.UsersViewModel
import com.ricardofrango.firebook.users.data.UsersRepositoryImpl
import com.ricardofrango.firebook.users.domain.CreateUserUseCase
import com.ricardofrango.firebook.users.domain.GetUsersUseCase
import com.ricardofrango.firebook.users.domain.ResetUserPasswordUseCase
import com.ricardofrango.firebook.users.domain.UpdateUserUseCase
import com.ricardofrango.firebook.users.domain.UsersRepository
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
    single<UsersRepository> { UsersRepositoryImpl(get()) }
    single<CustomersRepository> { CustomersRepositoryImpl(get()) }
}

private val useCaseModule = module {
    factory { LoginUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { GetCurrentUserUseCase(get()) }
    factory { ObserveSignedInUseCase(get()) }
    factory { ObserveSignedInUserUseCase(get()) }
    factory { ChangePasswordUseCase(get()) }
    factory { GetUsersUseCase(get()) }
    factory { CreateUserUseCase(get()) }
    factory { UpdateUserUseCase(get()) }
    factory { ResetUserPasswordUseCase(get()) }
    factory { SearchCustomersUseCase(get()) }
    factory { GetCustomerUseCase(get()) }
    factory { SaveCustomerUseCase(get()) }
    factory { GetInstallationUseCase(get()) }
    factory { SaveInstallationUseCase(get()) }
    factory { GetTechniciansUseCase(get()) }
}

private val viewModelModule = module {
    viewModel { AppViewModel(get(), get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { HomeViewModel(get(), get()) }
    viewModel { UsersViewModel(get(), get()) }
    viewModel { params -> UserFormViewModel(params.getOrNull(), get(), get(), get(), get()) }
    viewModel { ChangePasswordViewModel(get(), get()) }
    viewModel { CustomersViewModel(get()) }
    viewModel { params -> CustomerDetailsViewModel(params.get(), get()) }
    viewModel { params -> CustomerFormViewModel(params.getOrNull(), get()) }
    viewModel { params -> InstallationDetailsViewModel(params.get(), get()) }
    viewModel { params -> InstallationFormViewModel(params.get(), params.get(), params.getOrNull(), get(), get()) }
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
