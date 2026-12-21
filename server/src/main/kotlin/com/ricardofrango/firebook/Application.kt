package com.ricardofrango.firebook

import com.ricardofrango.firebook.api.ApiHeaders
import com.ricardofrango.firebook.auth.api.ErrorCodes
import com.ricardofrango.firebook.auth.api.ErrorResponse
import com.ricardofrango.firebook.auth.data.PostgresFailedLoginRepository
import com.ricardofrango.firebook.auth.data.PostgresSessionRepository
import com.ricardofrango.firebook.auth.data.PostgresUserRepository
import com.ricardofrango.firebook.auth.domain.AuthPolicy
import com.ricardofrango.firebook.auth.domain.BootstrapAdminUseCase
import com.ricardofrango.firebook.auth.domain.ChangePasswordUseCase
import com.ricardofrango.firebook.auth.domain.LoginUseCase
import com.ricardofrango.firebook.auth.domain.LogoutUseCase
import com.ricardofrango.firebook.auth.domain.RefreshSessionUseCase
import com.ricardofrango.firebook.auth.domain.ValidateSessionUseCase
import com.ricardofrango.firebook.auth.routes.authRoutes
import com.ricardofrango.firebook.auth.routes.configureAuthentication
import com.ricardofrango.firebook.auth.security.BcryptPasswordHasher
import com.ricardofrango.firebook.auth.security.JwtService
import com.ricardofrango.firebook.auth.security.SecurePasswordGenerator
import com.ricardofrango.firebook.config.ServerConfig
import com.ricardofrango.firebook.customers.data.PostgresCustomerRepository
import com.ricardofrango.firebook.customers.data.PostgresInstallationRepository
import com.ricardofrango.firebook.customers.domain.CreateCustomerUseCase
import com.ricardofrango.firebook.customers.domain.CreateInstallationUseCase
import com.ricardofrango.firebook.customers.domain.GetCustomerUseCase
import com.ricardofrango.firebook.customers.domain.GetInstallationUseCase
import com.ricardofrango.firebook.customers.domain.ListTechniciansUseCase
import com.ricardofrango.firebook.customers.domain.SearchCustomersUseCase
import com.ricardofrango.firebook.customers.domain.SearchInstallationsUseCase
import com.ricardofrango.firebook.customers.domain.UpdateCustomerUseCase
import com.ricardofrango.firebook.customers.domain.UpdateInstallationUseCase
import com.ricardofrango.firebook.customers.routes.CustomerUseCases
import com.ricardofrango.firebook.customers.routes.customersRoutes
import com.ricardofrango.firebook.database.connectExposed
import com.ricardofrango.firebook.database.createDataSource
import com.ricardofrango.firebook.database.isReachable
import com.ricardofrango.firebook.database.migrate
import com.ricardofrango.firebook.extinguishers.data.PostgresExtinguisherRepository
import com.ricardofrango.firebook.extinguishers.data.PostgresPhotoRepository
import com.ricardofrango.firebook.extinguishers.domain.DeletePhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.GetPhotoUseCase
import com.ricardofrango.firebook.extinguishers.domain.UploadPhotoUseCase
import com.ricardofrango.firebook.storage.FileStorage
import com.ricardofrango.firebook.extinguishers.domain.ChangeExtinguisherStatusUseCase
import com.ricardofrango.firebook.extinguishers.domain.CreateExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.DueDates
import com.ricardofrango.firebook.extinguishers.domain.GetExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.domain.ListExtinguishersUseCase
import com.ricardofrango.firebook.extinguishers.domain.UpdateExtinguisherUseCase
import com.ricardofrango.firebook.extinguishers.routes.ExtinguisherUseCases
import com.ricardofrango.firebook.extinguishers.routes.extinguishersRoutes
import com.ricardofrango.firebook.logging.RequestLogging
import com.ricardofrango.firebook.planning.data.PostgresPlanningRepository
import com.ricardofrango.firebook.database.PostgresTransactor
import com.ricardofrango.firebook.reports.data.PostgresReportRepository
import com.ricardofrango.firebook.reports.domain.IssueReportUseCase
import com.ricardofrango.firebook.reports.domain.ReportFiles
import com.ricardofrango.firebook.reports.pdf.ReportRenderer
import com.ricardofrango.firebook.reports.routes.ReportUseCases
import com.ricardofrango.firebook.reports.routes.reportsRoutes
import com.ricardofrango.firebook.planning.domain.ListDueExtinguishersUseCase
import com.ricardofrango.firebook.planning.domain.ListPlanningUseCase
import com.ricardofrango.firebook.planning.domain.MaintenanceSchedule
import com.ricardofrango.firebook.planning.domain.PlanningSummaryUseCase
import com.ricardofrango.firebook.planning.routes.planningRoutes
import com.ricardofrango.firebook.visits.data.PostgresVisitRepository
import com.ricardofrango.firebook.visits.domain.AddExtinguisherToVisitUseCase
import com.ricardofrango.firebook.visits.domain.GetVisitUseCase
import com.ricardofrango.firebook.visits.domain.OpenVisitUseCase
import com.ricardofrango.firebook.visits.domain.OfflinePackageUseCase
import com.ricardofrango.firebook.visits.domain.PrepareVisitUseCase
import com.ricardofrango.firebook.visits.domain.SaveVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.CorrectVisitRecordUseCase
import com.ricardofrango.firebook.visits.domain.ExtinguisherHistoryUseCase
import com.ricardofrango.firebook.visits.domain.ListVisitsAwaitingValidationUseCase
import com.ricardofrango.firebook.visits.domain.SubmitVisitUseCase
import com.ricardofrango.firebook.visits.domain.ValidateVisitUseCase
import com.ricardofrango.firebook.visits.routes.VisitUseCases
import com.ricardofrango.firebook.visits.routes.visitsRoutes
import com.ricardofrango.firebook.users.domain.CreateUserUseCase
import com.ricardofrango.firebook.users.domain.ListUsersUseCase
import com.ricardofrango.firebook.users.domain.ResetUserPasswordUseCase
import com.ricardofrango.firebook.users.domain.UpdateUserUseCase
import com.ricardofrango.firebook.users.routes.signersRoutes
import com.ricardofrango.firebook.users.routes.usersRoutes
import com.ricardofrango.firebook.users.domain.ListSignersUseCase
import com.ricardofrango.firebook.users.domain.SaveOwnSignatureUseCase
import io.ktor.http.*
import io.ktor.serialization.kotlinx.json.*
import io.ktor.server.application.*
import io.ktor.server.netty.*
import io.ktor.server.plugins.*
import io.ktor.server.plugins.contentnegotiation.*
import io.ktor.server.plugins.cors.routing.*
import io.ktor.server.plugins.statuspages.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import java.time.Clock

fun main(args: Array<String>) = EngineMain.main(args)

fun Application.module() {
    val serverConfig = ServerConfig.from(environment.config)
    log.info("Starting FireBook server in ${serverConfig.environment.id} environment")
    log.info("File storage: ${serverConfig.storage}")

    val dataSource = createDataSource(serverConfig.database)
    monitor.subscribe(ApplicationStopped) { dataSource.close() }
    val migrationsApplied = migrate(dataSource)
    log.info("Database ready, $migrationsApplied migration(s) applied")

    val database = connectExposed(dataSource)
    val clock = Clock.systemUTC()
    val users = PostgresUserRepository(database)
    val sessions = PostgresSessionRepository(database)
    val passwordHasher = BcryptPasswordHasher()
    val passwordGenerator = SecurePasswordGenerator()
    val jwtService = JwtService(serverConfig.auth, clock)
    val policy = AuthPolicy(refreshTokenTtl = serverConfig.auth.refreshTokenTtl)

    serverConfig.auth.bootstrapAdmin?.let { admin ->
        if (BootstrapAdminUseCase(users, passwordHasher, clock)(admin.email, admin.password, admin.name)) {
            log.info("Created bootstrap administrator ${admin.email}")
        }
    }

    // Numbering series the reports refer to; a series already stored is left as it is
    val reportRepository = PostgresReportRepository(database)
    reportRepository.seed(serverConfig.reportSeries)

    install(RequestLogging)
    install(ContentNegotiation) { json() }
    if (serverConfig.corsAllowedOrigins.isNotEmpty()) {
        install(CORS) {
            serverConfig.corsAllowedOrigins.forEach { origin ->
                val (scheme, host) = origin.split("://", limit = 2)
                allowHost(host, schemes = listOf(scheme))
            }
            allowHeader(HttpHeaders.Authorization)
            allowHeader(HttpHeaders.ContentType)
            allowHeader(ApiHeaders.APP_SESSION_ID)
            allowMethod(HttpMethod.Post)
            allowMethod(HttpMethod.Put)
            allowMethod(HttpMethod.Delete)
        }
    }
    install(StatusPages) {
        exception<BadRequestException> { call, _ ->
            call.respond(HttpStatusCode.BadRequest, ErrorResponse(ErrorCodes.INVALID_REQUEST, "The request body is not valid"))
        }
        exception<ContentTransformationException> { call, _ ->
            call.respond(
                HttpStatusCode.UnsupportedMediaType,
                ErrorResponse(ErrorCodes.INVALID_REQUEST, "The request body must be JSON"),
            )
        }
    }
    configureAuthentication(jwtService, ValidateSessionUseCase(users, sessions, clock))

    routing {
        get("/") {
            call.respondText(sayHello("Ktor"))
        }
        get("/health") {
            if (dataSource.isReachable()) {
                call.respondText("OK")
            } else {
                call.respondText("Database unavailable", status = HttpStatusCode.ServiceUnavailable)
            }
        }
        authRoutes(
            login = LoginUseCase(
                users, sessions, PostgresFailedLoginRepository(database), passwordHasher, jwtService, policy, clock,
            ),
            refreshSession = RefreshSessionUseCase(users, sessions, jwtService, policy, clock),
            logout = LogoutUseCase(sessions, clock),
            changePassword = ChangePasswordUseCase(users, sessions, passwordHasher, clock),
            users = users,
            saveSignature = SaveOwnSignatureUseCase(users, clock),
        )
        val customers = PostgresCustomerRepository(database)
        val installations = PostgresInstallationRepository(database)
        val getInstallation = GetInstallationUseCase(installations, customers)
        val schedule = MaintenanceSchedule(serverConfig.planning)
        val dueDates = DueDates(serverConfig.maintenanceIntervals)
        customersRoutes(
            CustomerUseCases(
                search = SearchCustomersUseCase(customers),
                get = GetCustomerUseCase(customers, installations),
                create = CreateCustomerUseCase(customers, clock),
                update = UpdateCustomerUseCase(customers, clock),
                getInstallation = getInstallation,
                createInstallation = CreateInstallationUseCase(installations, customers, users, clock),
                updateInstallation = UpdateInstallationUseCase(installations, users, clock),
                listTechnicians = ListTechniciansUseCase(users),
                searchInstallations = SearchInstallationsUseCase(installations, customers),
                schedule = schedule,
                clock = clock,
            ),
            users,
        )
        val extinguishers = PostgresExtinguisherRepository(database)
        val photos = PostgresPhotoRepository(database)
        val storage = FileStorage.from(serverConfig.storage)
        val reportFiles = ReportFiles(reportRepository, ReportRenderer(), storage)
        val createExtinguisher = CreateExtinguisherUseCase(extinguishers, getInstallation, clock)
        val changeExtinguisherStatus = ChangeExtinguisherStatusUseCase(extinguishers, getInstallation, clock)
        extinguishersRoutes(
            ExtinguisherUseCases(
                list = ListExtinguishersUseCase(extinguishers, getInstallation),
                get = GetExtinguisherUseCase(extinguishers, getInstallation),
                create = createExtinguisher,
                update = UpdateExtinguisherUseCase(extinguishers, clock),
                changeStatus = changeExtinguisherStatus,
                getInstallation = getInstallation,
                dueDates = dueDates,
                clock = clock,
                photos = photos,
                uploadPhoto = UploadPhotoUseCase(extinguishers, photos, storage, clock),
                getPhoto = GetPhotoUseCase(photos, storage),
                deletePhoto = DeletePhotoUseCase(photos, clock),
            ),
            users,
        )
        val visits = PostgresVisitRepository(database)
        val listSigners = ListSignersUseCase(users)
        val getVisit = GetVisitUseCase(visits, getInstallation, extinguishers)
        val planning = PostgresPlanningRepository(database)
        val prepareVisit = PrepareVisitUseCase(getInstallation, extinguishers, visits, dueDates, clock)
        visitsRoutes(
            VisitUseCases(
                prepare = prepareVisit,
                open = OpenVisitUseCase(getInstallation, extinguishers, visits, clock),
                get = getVisit,
                saveRecord = SaveVisitRecordUseCase(visits, changeExtinguisherStatus, clock),
                addExtinguisher = AddExtinguisherToVisitUseCase(visits, createExtinguisher, extinguishers, getInstallation, changeExtinguisherStatus),
                submit = SubmitVisitUseCase(getVisit, visits, users, clock),
                awaitingValidation = ListVisitsAwaitingValidationUseCase(visits, getVisit),
                history = ExtinguisherHistoryUseCase(visits, getInstallation),
                correct = CorrectVisitRecordUseCase(visits, clock),
                validate = ValidateVisitUseCase(
                    getVisit, visits, installations, extinguishers, changeExtinguisherStatus, clock,
                    transactor = PostgresTransactor(database),
                    issueReport = IssueReportUseCase(reportRepository, serverConfig.reportSeries, users, clock),
                    afterValidation = { reportFiles.store(it) },
                ),
                visits = visits,
                reports = reportRepository,
                offlinePackage = OfflinePackageUseCase(planning, schedule, prepareVisit, getVisit, visits, listSigners, clock),
            ),
            users,
        )
        reportsRoutes(ReportUseCases(reportRepository, reportFiles, getInstallation), users)
        val dueExtinguishers = ListDueExtinguishersUseCase(planning, extinguishers, dueDates, clock)
        planningRoutes(
            list = ListPlanningUseCase(planning, schedule, clock),
            summary = PlanningSummaryUseCase(planning, schedule, dueExtinguishers, clock),
            dueExtinguishers = dueExtinguishers,
            visits = visits,
            users = users,
            clock = clock,
        )
        usersRoutes(
            listUsers = ListUsersUseCase(users),
            createUser = CreateUserUseCase(users, passwordHasher, passwordGenerator, clock),
            updateUser = UpdateUserUseCase(users, sessions, clock),
            resetPassword = ResetUserPasswordUseCase(users, sessions, passwordHasher, passwordGenerator, clock),
        )
        signersRoutes(listSigners)
    }
}
