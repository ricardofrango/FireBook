package com.ricardofrango.firebook.di

import com.ricardofrango.firebook.auth.data.AuthRepositoryImpl
import com.ricardofrango.firebook.auth.data.SessionStore
import com.ricardofrango.firebook.credentials.PasswordSaveRequests
import com.ricardofrango.firebook.auth.data.TokenStorage
import com.ricardofrango.firebook.auth.domain.AuthRepository
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.SaveSignatureUseCase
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
import com.ricardofrango.firebook.extinguishers.data.ExtinguishersRepositoryImpl
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.DeletePhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.GetPhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.UploadPhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.ExtinguishersRepository
import com.ricardofrango.firebook.extinguishers.domain.GetExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.extinguishers.domain.SaveExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.SearchInstallationsUseCase
import com.ricardofrango.firebook.presentation.extinguisher.ExtinguisherDetailsViewModel
import com.ricardofrango.firebook.presentation.extinguisherform.ExtinguisherFormViewModel
import com.ricardofrango.firebook.presentation.extinguishers.ExtinguishersViewModel
import com.ricardofrango.firebook.network.AppSession
import com.ricardofrango.firebook.photos.ImageCompressor
import com.ricardofrango.firebook.photos.createImageCompressor
import com.ricardofrango.firebook.planning.data.PlanningRepositoryImpl
import com.ricardofrango.firebook.planning.domain.GetDueExtinguishersUseCase
import com.ricardofrango.firebook.planning.domain.GetPlanningSummaryUseCase
import com.ricardofrango.firebook.planning.domain.GetPlanningUseCase
import com.ricardofrango.firebook.planning.domain.PlanningRepository
import com.ricardofrango.firebook.offline.PendingOfflineChanges
import com.ricardofrango.firebook.presentation.account.AccountViewModel
import com.ricardofrango.firebook.presentation.dueextinguishers.DueExtinguishersViewModel
import com.ricardofrango.firebook.presentation.planning.PlanningViewModel
import com.ricardofrango.firebook.network.createHttpClient
import com.ricardofrango.firebook.presentation.app.AppViewModel
import com.ricardofrango.firebook.presentation.changepassword.ChangePasswordViewModel
import com.ricardofrango.firebook.presentation.theme.ThemeSettings
import com.ricardofrango.firebook.settings.DeviceSettings
import com.ricardofrango.firebook.offline.NoOfflineHome
import com.ricardofrango.firebook.offline.OfflineHomeSource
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
import com.ricardofrango.firebook.presentation.visit.VisitConcludeViewModel
import com.ricardofrango.firebook.presentation.visit.VisitRecordViewModel
import com.ricardofrango.firebook.presentation.visit.VisitReviewViewModel
import com.ricardofrango.firebook.presentation.visit.VisitValidationViewModel
import com.ricardofrango.firebook.presentation.visit.VisitStartViewModel
import com.ricardofrango.firebook.presentation.visit.VisitViewModel
import com.ricardofrango.firebook.visits.data.VisitsRepositoryImpl
import com.ricardofrango.firebook.visits.domain.AddVisitExtinguisherUseCase
import com.ricardofrango.firebook.visits.domain.CorrectVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.GetSignersUseCase
import com.ricardofrango.firebook.visits.domain.ListVisitsAwaitingValidationUseCase
import com.ricardofrango.firebook.visits.domain.ValidateVisitUseCase
import com.ricardofrango.firebook.visits.domain.GetExtinguisherHistoryUseCase
import com.ricardofrango.firebook.visits.domain.GetReportPdfUseCase
import com.ricardofrango.firebook.visits.domain.ListInstallationReportsUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitInProgressUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.OpenVisitUseCase
import com.ricardofrango.firebook.visits.domain.PrepareVisitUseCase
import com.ricardofrango.firebook.visits.domain.SaveVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.SubmitVisitUseCase
import com.ricardofrango.firebook.visits.domain.VisitsRepository
import org.koin.core.context.startKoin
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module
import org.koin.mp.KoinPlatformTools

private val dataModule = module {
    single { SessionStore(get()) }
    single { PasswordSaveRequests() }
    single<ImageCompressor> { createImageCompressor() }
    single { AppSession() }
    single { createHttpClient(get(), get(), get()) }
    single<AuthRepository> { AuthRepositoryImpl(get(), get(), get()) }
    single<UsersRepository> { UsersRepositoryImpl(get()) }
    single<CustomersRepository> { CustomersRepositoryImpl(get()) }
    single<ExtinguishersRepository> { ExtinguishersRepositoryImpl(get()) }
    single<PlanningRepository> { PlanningRepositoryImpl(get()) }
    single<VisitsRepository> { VisitsRepositoryImpl(get()) }
    // Replaced on Android by the offline module, which counts the outbox
    single { PendingOfflineChanges.None }
    single { ThemeSettings(get()) }
}

private val useCaseModule = module {
    factory { LoginUseCase(get()) }
    factory { LogoutUseCase(get()) }
    factory { GetCurrentUserUseCase(get()) }
    factory { ObserveSignedInUseCase(get()) }
    factory { ObserveSignedInUserUseCase(get()) }
    factory { ChangePasswordUseCase(get()) }
    factory { SaveSignatureUseCase(get()) }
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
    factory { ListExtinguishersUseCase(get()) }
    factory { GetExtinguisherUseCase(get()) }
    factory { SaveExtinguisherUseCase(get()) }
    factory { ChangeExtinguisherStatusUseCase(get()) }
    factory { GetPhotoUseCase(get()) }
    factory { UploadPhotoUseCase(get(), get()) }
    factory { DeletePhotoUseCase(get()) }
    factory { SearchInstallationsUseCase(get()) }
    factory { GetPlanningUseCase(get()) }
    factory { GetPlanningSummaryUseCase(get()) }
    factory { GetDueExtinguishersUseCase(get()) }
    factory { PrepareVisitUseCase(get()) }
    factory { OpenVisitUseCase(get()) }
    factory { GetVisitUseCase(get()) }
    factory { GetVisitInProgressUseCase(get()) }
    factory { SaveVisitRecordUseCase(get()) }
    factory { AddVisitExtinguisherUseCase(get()) }
    factory { SubmitVisitUseCase(get()) }
    factory { GetSignersUseCase(get()) }
    factory { GetExtinguisherHistoryUseCase(get()) }
    factory { ListInstallationReportsUseCase(get()) }
    factory { GetReportPdfUseCase(get()) }
    factory { ListVisitsAwaitingValidationUseCase(get()) }
    factory { CorrectVisitRecordUseCase(get()) }
    factory { ValidateVisitUseCase(get()) }
}

private val viewModelModule = module {
    viewModel { AppViewModel(get(), get()) }
    viewModel { LoginViewModel(get(), get()) }
    viewModel { HomeViewModel(get(), get(), getOrNull<OfflineHomeSource>() ?: NoOfflineHome) }
    viewModel { AccountViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { params -> PlanningViewModel(params.get(), get(), get()) }
    // The signed-in user, or null before it is loaded
    viewModel { params -> DueExtinguishersViewModel(params.getOrNull(), get()) }
    viewModel { UsersViewModel(get(), get()) }
    viewModel { params -> UserFormViewModel(params.getOrNull(), get(), get(), get(), get()) }
    viewModel { ChangePasswordViewModel(get(), get(), get(), get(), get()) }
    viewModel { CustomersViewModel(get()) }
    viewModel { params -> CustomerDetailsViewModel(params.get(), get()) }
    viewModel { params -> CustomerFormViewModel(params.getOrNull(), get()) }
    viewModel { params -> InstallationDetailsViewModel(params.get(), get(), get(), get(), get()) }
    viewModel { params -> ExtinguishersViewModel(params.get(), get(), get()) }
    viewModel { params -> ExtinguisherDetailsViewModel(params.get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    // Installation id, the extinguisher being edited (or null), and the one a new extinguisher replaces (or null)
    viewModel { params -> ExtinguisherFormViewModel(params[0], params[1], params[2], get(), get(), get()) }
    viewModel { params -> InstallationFormViewModel(params.get(), params.get(), params.getOrNull(), get(), get()) }
    viewModel { params -> VisitStartViewModel(params.get(), get(), get()) }
    viewModel { params -> VisitViewModel(params.get(), get(), get()) }
    // Visit id, extinguisher id, and whether the user may correct a submitted visit
    viewModel { params -> VisitRecordViewModel(params[0], params[1], get(), get(), get(), canCorrect = params[2]) }
    viewModel { VisitValidationViewModel(get()) }
    viewModel { params -> VisitReviewViewModel(params.get(), get(), get(), get()) }
    viewModel { params -> VisitConcludeViewModel(params.get(), get(), get(), get(), get(), get()) }
}

/** The modules every platform loads, in order. */
internal fun appModules(config: AppConfig, tokenStorage: TokenStorage, deviceSettings: DeviceSettings): List<Module> {
    val platformModule: Module = module {
        single { config }
        single { tokenStorage }
        single { deviceSettings }
    }
    return listOf(platformModule, dataModule, useCaseModule, viewModelModule)
}

/**
 * Starts dependency injection. Each platform entry point calls it once, before showing [com.ricardofrango.firebook.App],
 * with its build configuration, its secure [tokenStorage], and its [deviceSettings] (plain settings such as the theme).
 * Later calls do nothing.
 *
 * [extraModules] are loaded after the shared ones and may replace their bindings: the Android app passes its offline
 * module, which replaces the online `VisitsRepository`. iOS and the web pass none.
 */
fun initKoin(config: AppConfig, tokenStorage: TokenStorage, deviceSettings: DeviceSettings, extraModules: List<Module> = emptyList()) {
    if (KoinPlatformTools.defaultContext().getOrNull() != null) return
    startKoin {
        allowOverride(true)
        modules(appModules(config, tokenStorage, deviceSettings) + extraModules)
    }
}
