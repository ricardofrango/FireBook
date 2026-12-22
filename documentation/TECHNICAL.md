# FireBook - Technical Architecture & Implementation Guide

This document contains technical decisions, architecture patterns, and implementation guidance for FireBook development.

## Architecture Overview

### Core Architecture Pattern: MVVM + Clean Architecture

FireBook follows **MVVM (Model-View-ViewModel)** combined with **Clean Architecture** principles:

```
┌─────────────────────────────────────────────────┐
│              UI Layer (Compose)                 │
│  Views (Reusable across Android/iOS/Desktop)   │
└────────────────┬────────────────────────────────┘
                 │
                 │ (1:1 relationship)
                 ▼
┌─────────────────────────────────────────────────┐
│         Presentation Layer (MVVM)               │
│  ViewModels (emit UI States)                    │
│  UI States (separate files per screen)          │
└────────────────┬────────────────────────────────┘
                 │
                 │ (uses)
                 ▼
┌─────────────────────────────────────────────────┐
│          Domain Layer (Business Logic)          │
│  Use Cases (Single Responsibility Principle)    │
│  Entities & Value Objects                       │
│  Repository Interfaces                          │
└────────────────┬────────────────────────────────┘
                 │
                 │ (implements)
                 ▼
┌─────────────────────────────────────────────────┐
│            Data Layer (Access)                  │
│  Repositories (Network & Database)              │
│  Data Sources (Remote API, Local DB)            │
│  Models (DTOs, Entities)                        │
└─────────────────────────────────────────────────┘
```

### Recommended Folder Structure

```
FireBook/
├── shared/
│   ├── domain/
│   │   ├── usecases/              # Business logic, 1 usecase per file
│   │   ├── entities/              # Domain entities
│   │   ├── repositories/          # Repository interfaces (contracts)
│   │   └── models/                # Value objects
│   │
│   ├── data/
│   │   ├── repositories/          # Repository implementations
│   │   ├── datasources/
│   │   │   ├── remote/            # API client calls
│   │   │   └── local/             # Database access (if mobile db added)
│   │   ├── models/                # DTOs, database entities
│   │   └── mappers/               # DTO ↔ Domain entity conversion
│   │
│   ├── presentation/
│   │   ├── viewmodels/            # ViewModels (1:1 with views)
│   │   ├── uistates/              # UI state classes (separate files)
│   │   ├── screens/               # Compose screens/views
│   │   ├── components/            # Reusable Compose components
│   │   └── navigation/            # Navigation graph
│   │
│   └── di/                        # Dependency injection (Koin/Hilt)
│
├── composeApp/                    # Platform entry points
│   ├── src/androidMain/
│   ├── src/iosMain/
│   └── src/desktopMain/
│
├── androidApp/                    # Android-specific integrations
├── backend/                       # Ktor/Spring Boot server
└── documentation/                 # Requirements and guidelines
```

## Layered Architecture Details

### 1. Domain Layer (Business Logic)

**Use Cases** - One use case per file, implements single responsibility:

```kotlin
// usecases/CreateMaintenanceVisitUseCase.kt
class CreateMaintenanceVisitUseCase(
    private val maintenanceRepository: MaintenanceRepository,
    private val auditRepository: AuditRepository
) {
    suspend operator fun invoke(command: CreateVisitCommand): Result<MaintenanceVisit> {
        // Single responsibility: Create a maintenance visit
        // No UI concerns, no platform specifics
        return try {
            val visit = maintenanceRepository.create(command)
            auditRepository.log(AuditEvent.VisitCreated(visit.id))
            Result.success(visit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
```

**Repository Interfaces** (contracts, no implementation):

```kotlin
// repositories/MaintenanceRepository.kt
interface MaintenanceRepository {
    suspend fun create(command: CreateVisitCommand): MaintenanceVisit
    suspend fun getById(id: UUID): MaintenanceVisit?
    suspend fun update(visit: MaintenanceVisit): MaintenanceVisit
    suspend fun list(filters: MaintenanceFilters): List<MaintenanceVisit>
}
```

**Entities** (domain objects, immutable):

```kotlin
data class MaintenanceVisit(
    val id: UUID,
    val workOrderId: UUID,
    val technicianId: UUID,
    val startTime: LocalDateTime,
    val equipment: List<EquipmentInspection>,
    val status: VisitStatus,
    val version: Int
)
```

### 2. Data Layer (Data Access)

**Repository Implementation** (implements interface, handles data source selection):

```kotlin
// repositories/MaintenanceRepositoryImpl.kt
class MaintenanceRepositoryImpl(
    private val remoteDataSource: MaintenanceRemoteDataSource,
    private val localDataSource: MaintenanceLocalDataSource,
    private val mapper: MaintenanceMapper
) : MaintenanceRepository {
    override suspend fun create(command: CreateVisitCommand): MaintenanceVisit {
        // Try network first, fallback to local for offline mode
        return try {
            val dto = remoteDataSource.createVisit(command)
            val entity = mapper.fromDtoToDomain(dto)
            localDataSource.save(entity)  // Cache locally
            entity
        } catch (e: NetworkException) {
            // Offline: save locally, sync later
            val entity = command.toDomain()
            localDataSource.saveForSync(entity)
            entity
        }
    }
}
```

**Data Sources** (actual API/DB calls):

```kotlin
// datasources/remote/MaintenanceRemoteDataSource.kt
class MaintenanceRemoteDataSource(private val apiClient: MaintenanceApiClient) {
    suspend fun createVisit(command: CreateVisitCommand): MaintenanceVisitDTO {
        return apiClient.post("/maintenance-visits", command.toDTO())
    }
}

// datasources/local/MaintenanceLocalDataSource.kt
class MaintenanceLocalDataSource(private val database: FireBookDatabase) {
    suspend fun save(entity: MaintenanceVisit) {
        database.maintenanceDao().insert(entity.toDbEntity())
    }
}
```

### 3. Presentation Layer (MVVM)

**Screen structure (rule).** Each screen has its own package under `presentation/<screen>/` with three files:

| File | Contains |
|------|----------|
| `<Name>Screen.kt` | `<Name>Screen(viewModel = koinViewModel())`, which collects the UI state, and a stateless `<Name>Content(uiState, callbacks)` that draws it. Previews use `<Name>Content` |
| `<Name>ViewModel.kt` | `class <Name>ViewModel(...) : ViewModel()`. The constructor receives **use cases only** (for example `LoginUseCase`, `RegisterUseCase`), never repositories or HTTP clients. It exposes `uiState: StateFlow<<Name>UiState>` |
| `<Name>UiState.kt` | `sealed interface <Name>UiState` with the possible states, usually `Idle`, `Loading`, and `Error(...)`, plus a content state when the screen shows loaded data |

Example: `presentation/login/LoginScreen.kt`, `LoginViewModel.kt`, `LoginUiState.kt`. Text typed into a form stays in the screen (`rememberSaveable`; never for passwords); the UI state holds only what the ViewModel decides. Use cases live in `<feature>/domain`, and ViewModels are registered in `di/Koin.kt`.

The examples below predate this rule and show the general MVVM idea; new screens follow the table above.

**UI States** (separate files, immutable data classes):

```kotlin
// uistates/MaintenanceScreenState.kt
data class MaintenanceScreenState(
    val isLoading: Boolean = false,
    val visits: List<MaintenanceVisitUI> = emptyList(),
    val selectedVisit: MaintenanceVisitUI? = null,
    val error: String? = null,
    val syncStatus: SyncStatus = SyncStatus.IDLE
)

// uistates/CreateVisitDialogState.kt
data class CreateVisitDialogState(
    val isOpen: Boolean = false,
    val isSaving: Boolean = false,
    val workOrders: List<WorkOrderUI> = emptyList(),
    val selectedWorkOrderId: UUID? = null,
    val selectedTechnicianId: UUID? = null,
    val error: String? = null
)
```

**ViewModels** (1:1 with screens, emits UI states):

```kotlin
// viewmodels/MaintenanceViewModel.kt
class MaintenanceViewModel(
    private val createMaintenanceVisitUseCase: CreateMaintenanceVisitUseCase,
    private val listMaintenanceVisitsUseCase: ListMaintenanceVisitsUseCase,
    private val getMaintenanceVisitUseCase: GetMaintenanceVisitUseCase
) : ViewModel() {
    
    private val _uiState = MutableStateFlow(MaintenanceScreenState())
    val uiState: StateFlow<MaintenanceScreenState> = _uiState.asStateFlow()
    
    private val _dialogState = MutableStateFlow(CreateVisitDialogState())
    val dialogState: StateFlow<CreateVisitDialogState> = _dialogState.asStateFlow()
    
    init {
        loadVisits()
    }
    
    fun loadVisits() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            try {
                val visits = listMaintenanceVisitsUseCase()
                    .map { it.toUI() }
                _uiState.update { it.copy(visits = visits, isLoading = false) }
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.message, isLoading = false) }
            }
        }
    }
    
    fun createVisit(workOrderId: UUID, technicianId: UUID) {
        viewModelScope.launch {
            _dialogState.update { it.copy(isSaving = true) }
            try {
                val command = CreateVisitCommand(workOrderId, technicianId)
                createMaintenanceVisitUseCase(command).getOrThrow()
                _dialogState.update { CreateVisitDialogState(isOpen = false) }
                loadVisits()  // Refresh list
            } catch (e: Exception) {
                _dialogState.update { it.copy(error = e.message, isSaving = false) }
            }
        }
    }
}
```

### 4. UI Layer (Compose - Shared Across All Platforms)

**Composable View** (reusable, platform-agnostic):

```kotlin
// screens/MaintenanceScreen.kt
@Composable
fun MaintenanceScreen(
    viewModel: MaintenanceViewModel = koinViewModel(),
    onVisitSelected: (UUID) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val dialogState by viewModel.dialogState.collectAsState()
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Button(
            onClick = { viewModel.showCreateDialog() },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Nova Manutenção")
        }
        
        when {
            uiState.isLoading -> {
                CircularProgressIndicator()
            }
            uiState.error != null -> {
                ErrorMessage(uiState.error!!)
            }
            else -> {
                MaintenanceList(
                    visits = uiState.visits,
                    onVisitSelected = onVisitSelected
                )
            }
        }
    }
    
    if (dialogState.isOpen) {
        CreateVisitDialog(
            state = dialogState,
            onConfirm = { workOrderId, technicianId ->
                viewModel.createVisit(workOrderId, technicianId)
            },
            onDismiss = { viewModel.closeDialog() }
        )
    }
}
```

## Technology Stack

### Mobile/Desktop (KMP - MVVM + Clean Architecture)

**Languages & Frameworks:**
- **Language:** Kotlin Multiplatform
- **UI Framework:** Compose Multiplatform (shared across Android/iOS/Desktop)
- **Async:** Coroutines + Flow (for state management)
- **DI:** Koin (multiplatform dependency injection), set up in `app/shared` `di/Koin.kt`
- **Navigation:** Navigation Compose for Compose Multiplatform (`org.jetbrains.androidx.navigation`)

**Networking & Storage:**
- **HTTP Client:** Ktor Client
- **Serialization:** Kotlinx Serialization
- **Local Database:** SQLDelight (shared between Android/iOS)
- **Encryption:** Platform-native (Keystore Android, Keychain iOS)

**Platform-Specific:**
- **Camera:** CameraX (Android), AVFoundation (iOS)
- **QR Code (not used for now, decision 24; if adopted later):** MLKit (Android), Vision framework (iOS)

### Backend

- **Framework:** Ktor Server or Spring Boot
- **Language:** Kotlin
- **Database:** PostgreSQL, queried through Exposed (DSL), schema managed by Flyway
- **Object Storage:** AWS S3, Azure Blob, or similar

### Quality & Build

- **Testing:** 
  - Unit tests (domain layer - business logic)
  - Integration tests (data layer - repositories)
  - UI tests (Compose preview + platform-specific)
- **CI/CD:** GitHub Actions

## Platform Strategy: Android, iOS, and Web in Parallel

**NOT a future consideration** - Android, iOS, and the web app are built together:

### Every Screen Supports Android, iOS, and Web (rule)

- Every screen must work on **Android, iOS, and the web** (`app/webApp`, Kotlin/Wasm and JS). A screen is not done until it builds and runs on all three;
- Screens live in `app/shared` `commonMain`. Code for only one platform goes in that platform's source set (`androidMain`, `iosMain`, `webMain`) behind a common interface;
- Layouts must work from phone width to a desktop browser window. For example, forms are centered with a maximum width instead of stretching across the screen.

### Design system
- The designs live in Claude Design: [FireBook — Ecrãs iniciais](https://claude.ai/artifact/KqopPM4wybvTHWxvnBdWuP). New screens are designed there first;
- `presentation/theme`: `FireBookTheme` (Material 3) with the light and dark color schemes, the type scale, and shapes. The theme follows the system light or dark setting unless the user chose "Claro" or "Escuro" in "A minha conta" (`ThemeSettings`, kept on the device in `DeviceSettings`: shared preferences on Android, user defaults on iOS, the browser's local storage on the web; read at the app's root so a choice applies at once, by `MainActivity` for the system bar icons, and on iOS by `InterfaceStyleFollowsTheme`, which sets `overrideUserInterfaceStyle` on the window so the status bar follows. Android's window theme `Theme.FireBook` has a light and a `values-night` background, so a cold start follows at least the system before Compose draws). The navy primary is the main color; the orange-red tertiary is the brand accent and is never used for errors;
- Font: Inter, bundled in `composeResources/font` so all platforms render the same text (license in `licenses/Inter-LICENSE.txt`);
- `presentation/components`: shared building blocks. Use them instead of raw Material components so screens stay consistent: `FireBookTextField` (label inside the box, error message with icon), `ErrorAlert`, `PrimaryButton` (56dp, optional loading spinner), `SecondaryButton`, `LinkButton` (underlined text action, 48dp tall), `FireBookLogo` / `FireBookMark`, `SkeletonBlock`. Icons from the design are in `FireBookIcons`;
- Layout: screens switch to the wide layout at 840dp width (web and tablets), for example login with a brand panel and the home shell with a navigation rail instead of the bottom bar. Touch targets are at least 48dp; keyboard focus shows a 3dp ring;
- The environment banner (`DEV` amber, `STG` teal) sits at the top in non-prod builds;
- Screen changes slide (300ms, `presentation/main/NavTransitions.kt`): a new screen enters from the right and the current one leaves to the left; going back reverses it. Switching sections in the navigation bar or rail does not animate. On phones the bottom navigation bar is part of each tab screen ("Início", "Utilizadores", `TabScreen`), so it slides out and back in with that screen and always shows its section selected; the rail on wide screens stays fixed. On wide screens, a side panel (the user form) slides in from the right over the page instead of the whole page sliding, and slides out before it closes.

### Compose Multiplatform Coverage

- **100% of UI code** shared via Compose Multiplatform
- Same composables on Android, iOS, and the web
- Single source of truth for UI logic

### Platform-Specific Only When Necessary

| Feature | Android | iOS | Approach |
|---------|---------|-----|----------|
| Camera | CameraX | AVFoundation | Expect/Actual interfaces |
| QR Scan (not used for now, decision 24) | MLKit | Vision Framework | Expect/Actual interfaces |
| Local DB | SQLDelight | SQLDelight | Shared (SQLDelight supports iOS) |
| Encryption | Keystore | Keychain | Native wrappers behind a common interface (web: see Authentication and sessions) |
| Notifications | Firebase Cloud Messaging | APNs | Wrapper interface + implementations |

### Expect/Actual Pattern for Platform Code

```kotlin
// In shared code
expect class PlatformCamera {
    /** Takes a photo and returns it as JPEG bytes, or null if cancelled. */
    suspend fun takePhoto(): ByteArray?
}

// androidMain
actual class PlatformCamera {
    actual suspend fun takePhoto(): ByteArray? {
        // CameraX implementation
    }
}

// iosMain
actual class PlatformCamera {
    actual suspend fun takePhoto(): ByteArray? {
        // AVFoundation implementation
    }
}
```

### Build & Release Strategy

- **Development:** Xcode for iOS, Android Studio for Android (both build from shared code)
- **CI/CD:** Separate build jobs for each platform, same shared code
- **Release:** Parallel releases to App Store and Play Store
- **Versioning:** Same version across platforms

## Repository Pattern (Network + Database)

Repositories call the server through the shared Ktor client and map its answers to domain results. The one exception is `VisitsRepository` on Android, which is offline-first (see Offline & Sync Architecture).

## Use Case Design (Single Responsibility)

### Good: Single, Clear Purpose

```kotlin
// Each usecase has ONE responsibility
class CreateMaintenanceVisitUseCase(repo: MaintenanceRepository) {
    suspend operator fun invoke(cmd: CreateVisitCommand): Result<MaintenanceVisit>
}

class ValidateMaintenanceVisitUseCase(repo: MaintenanceRepository) {
    suspend operator fun invoke(id: UUID): Result<ValidationResult>
}

class SyncMaintenanceVisitsUseCase(repo: MaintenanceRepository) {
    suspend operator fun invoke(): Result<SyncReport>
}
```

### Bad: Multiple Responsibilities (Avoid)

```kotlin
// DON'T do this - too many responsibilities
class MaintenanceManager(repo: MaintenanceRepository) {
    suspend fun create(cmd: CreateVisitCommand): Result<MaintenanceVisit>
    suspend fun validate(id: UUID): Result<ValidationResult>
    suspend fun sync(): Result<SyncReport>
    suspend fun delete(id: UUID): Result<Unit>
    suspend fun export(format: String): Result<ByteArray>
}
```

## UI State Management

### State Flow Pattern

```kotlin
class SomeViewModel : ViewModel() {
    // Internal mutable state
    private val _uiState = MutableStateFlow(SomeScreenState())
    
    // Public read-only state
    val uiState: StateFlow<SomeScreenState> = _uiState.asStateFlow()
    
    // Update state
    fun doSomething() {
        viewModelScope.launch {
            _uiState.update { current ->
                current.copy(isLoading = true)
            }
            try {
                val result = someUseCase()
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        data = result
                    )
                }
            } catch (e: Exception) {
                _uiState.update { current ->
                    current.copy(
                        isLoading = false,
                        error = e.message
                    )
                }
            }
        }
    }
}
```

### UI State Classes (Separate Files)

New screens use a sealed interface (see Presentation Layer, Screen structure):

```kotlin
// presentation/login/LoginUiState.kt
sealed interface LoginUiState {
    data object Idle : LoginUiState
    data object Loading : LoginUiState
    data class Error(val error: LoginError) : LoginUiState
}
```

Older example with a data class:

```kotlin
// uistates/SomeScreenState.kt - One file per screen
@Serializable
data class SomeScreenState(
    val isLoading: Boolean = false,
    val data: List<SomeItem> = emptyList(),
    val selectedId: UUID? = null,
    val error: String? = null,
    val message: String? = null
)
```

## Dependency Injection (Koin)

### Module Organization

```kotlin
// di/UseCaseModule.kt
val useCaseModule = module {
    factory { CreateMaintenanceVisitUseCase(get()) }
    factory { ListMaintenanceVisitsUseCase(get()) }
    factory { SyncMaintenanceVisitsUseCase(get()) }
}

// di/RepositoryModule.kt
val repositoryModule = module {
    single<MaintenanceRepository> {
        MaintenanceRepositoryImpl(get(), get())
    }
}

// di/DataSourceModule.kt
val dataSourceModule = module {
    single { MaintenanceRemoteDataSource(get()) }
    single { MaintenanceLocalDataSource(get()) }
}

// di/ViewModelModule.kt
val viewModelModule = module {
    viewModelFactory { MaintenanceViewModel(get(), get(), get()) }
}

// App startup
val appModules = listOf(
    useCaseModule,
    repositoryModule,
    dataSourceModule,
    viewModelModule
)

// In your App
startKoin {
    modules(appModules)
}
```

## Testing Strategy

### Domain Layer (Use Cases) - Most Important

```kotlin
// tests/domain/CreateMaintenanceVisitUseCaseTest.kt
class CreateMaintenanceVisitUseCaseTest {
    private val mockRepository = mockk<MaintenanceRepository>()
    private val useCase = CreateMaintenanceVisitUseCase(mockRepository)
    
    @Test
    fun `should create visit successfully`() = runTest {
        val command = CreateVisitCommand(...)
        val expected = MaintenanceVisit(...)
        
        coEvery { mockRepository.create(command) } returns expected
        
        val result = useCase(command)
        
        assertEquals(Result.success(expected), result)
        coVerify { mockRepository.create(command) }
    }
}
```

### Presentation Layer (ViewModels)

```kotlin
// tests/presentation/MaintenanceViewModelTest.kt
class MaintenanceViewModelTest {
    private val mockUseCases = // mocks
    private val viewModel = MaintenanceViewModel(mockUseCases)
    
    @Test
    fun `loadVisits updates UI state`() = runTest {
        advanceUntilIdle()  // Complete loading
        
        val state = viewModel.uiState.value
        assertTrue(state.visits.isNotEmpty())
        assertFalse(state.isLoading)
    }
}
```

### Web code in a real browser

Code that uses browser APIs (the photo compressor, the Credential Management calls) cannot run in the JVM tests. Tests in `app/shared/src/webTest` run in headless Chrome through Karma, for both web targets, with `CHROME_BIN` set to a Chrome install (on macOS `/Applications/Google Chrome.app/Contents/MacOS/Google Chrome`):

```
./gradlew :app:shared:wasmJsBrowserTest -x checkComposeUiTestConfigurationForWasmJs
./gradlew :app:shared:jsBrowserTest -x checkComposeUiTestConfigurationForJs
```

`-x` skips a Compose check that wants an executable web binary, which this library module does not have (only `app/webApp` does); no Compose UI test runs here. `app/shared/karma.config.d/mocha-timeout.js` raises the test timeout to 60 s, because encoding photos takes longer than mocha's default 2 s. The common tests run in the browser too, so a run takes a few minutes. `ci.yml` can run them in CI, but only by hand for now (below).

### UI Layer (Compose Preview Tests)

```kotlin
// screens/MaintenanceScreenPreview.kt
@Preview
@Composable
fun MaintenanceScreenPreview() {
    MaintenanceScreen(
        viewModel = FakeMaintenanceViewModel(),  // Fake for preview
        onVisitSelected = {}
    )
}
```

## Offline & Sync Architecture

MVP-011. A technician carries out and submits a whole maintenance visit on Android with no connection, and it reaches the server once when the connection returns. **Android only**: iOS and the web keep the online `VisitsRepositoryImpl` and do not load any of this. Design: `documentation/specs/2026-11-25-offline-visits-design.md`; plan: `documentation/plans/2026-11-25-offline-visits.md`.

**Where the code is.** Shared logic in `app/shared/src/commonMain/.../offline` (`OfflineVisitStore`, `OfflineVisitsRepository`, `SyncEngine`, `DownloadOfflinePackageUseCase`, `openOfflineDatabase`) and `presentation/offline` (the "Preparar para sair" card, the sync chip and screens). Android only, in `androidMain/.../offline`: the encrypted driver and its key, `SyncScheduler`, `SyncWorker`, and the Koin module. The visit rules (statuses, blockers, record normalisation) are in `core` (`visits/VisitRules.kt`), shared by the server and the app.

**Local database.** SQLDelight (`FireBookDatabase`, `commonMain/sqldelight/.../Offline.sq`), encrypted with SQLCipher. Its key is 32 random bytes kept in app-private preferences, wrapped by an AES-GCM key of the Android Keystore (`DatabaseKey`); it is never stored in plain text. Tables: `package_meta` and `package_installation` (the downloaded package, as JSON of the API types), `local_visit` (visits opened or changed on the device, as `VisitResponse` JSON), `outbox` (the changes waiting to be sent, in `seq` order: method, path, body, `If-Match`, attempts, last error, conflict flag, refused flag and the server's message for it; the last two added by `2.sqm`, schema version 3; `package_meta.signers`, added by `3.sqm`, schema version 4) and `sync_log` (the last 200 outcomes, for diagnosis).

**Lost key.** The database is opened when the app starts (`openOfflineDatabase`, through `startOfflineSync()` in `FireBookApplication.onCreate`). The key is lost only when the Keystore no longer has the wrapping key (`getKey` returns null; `isKeyLost`), or when no key is stored in the preferences while the database file exists (`isStoredKeyMissing`): then, if a database existed, the app records a notice, deletes the database file and the key, and opens a new empty database. The notice is kept in separate preferences until the technician closes it: a dialog at the root of the app ("Dados do dispositivo apagados") says that the changes not yet sent were lost. Reading the key is tried 3 times (100 ms, 200 ms apart), since Keystore errors can pass; any Keystore error, including `UnrecoverableKeyException`, and a database that does not decrypt, are never treated as a lost key and delete nothing.

**Database that cannot be opened.** Any other open error is caught at start (`openOfflineStorage` → `OfflineStorage.Unavailable`): the app starts, the database and its key are kept, `VisitsRepository` is the online one (as on iOS), the sync is not started (the WorkManager job retries), and the home card, the sync chip of the home and visit screens, and the sync screen say "Trabalho sem ligação indisponível". The next start tries again.

**Download ("Preparar para sair").** `GET /technician/offline-package` returns the technician's own installations (usual technician) whose next maintenance is due this month or overdue, with their extinguishers and previous values, any visit in progress, the workshops, the rejection reasons and the `signers` (who can sign as technician in charge and as coordinator, as `GET /signers`, with their signatures). It replaces the earlier package in one transaction; visits on the device stay. The card on the home screen shows the last download and warns after 7 days. A package downloaded before schema 4 has no signers, so it is due for refresh whatever its age. When concluding, `VisitsRepository.signersOnDevice` shows the kept signers at once and `signers()` then asks the server, keeping its answer with the package; when the server does not give them, the package's are used, and the server checks them again when the submission is sent. The technician's own saved signature is kept with the session (`StoredUser.signature`), so it is also known offline.

**Refresh (HIGH-001).** Once a technician has prepared the package, it is downloaded again by itself when it is at least `OfflineConfig.packageMaxAge` (6 hours) old, or was downloaded by a build that did not keep the signers, and a connection is available (`PackageRefreshPolicy.kt` `isPackageDue`, `OfflinePackageRefresher`). Triggers on Android: app start; network available (after the pending changes are sent: `SyncEngine.syncOnce`, then the refresh); and the periodic WorkManager job `offline-package-refresh` (`PackageRefreshWorker`, every `packageMaxAge`, needs a connection). A technician who never prepared gets nothing downloaded. The refresh runs inside `SyncEngine.whenNotSyncing`, so it never overlaps a sync pass. A failed or unreachable refresh keeps the package on the device. It replaces only the package tables, so visits and the outbox are unchanged. Design: `documentation/specs/2026-12-04-offline-package-refresh-design.md`.

**Home without a connection (HIGH-004).** When the server cannot be reached, the home shows `HomeUiState.Offline` if the device holds the package: the "Preparar para sair" card, the date of the last download, and the installations of the package (`OfflineHomeRepository`, `OfflineHome`), each with "Iniciar manutenção" ("Continuar visita" when a visit of it is open on the device). The action opens the visit start screen, which works from the package; the installation detail and the planning lists stay online. Without a package the home keeps the error. `HomeViewModel` takes an `OfflineHomeSource`; on iOS and the web it is `NoOfflineHome`. Design: `documentation/specs/2026-12-14-offline-home-design.md`.

**Offline-first repository.** `OfflineVisitsRepository` replaces `VisitsRepository` on Android and wraps the online one. Visits of downloaded installations are prepared, opened, recorded and submitted on the device: each write changes `local_visit` and adds its outbox row in one transaction. Statuses and blockers come from the `core` rules. IDs of visits and added extinguishers are UUIDs made on the device; the visit date is the device's Lisbon date. Installations not downloaded, and the coordinator's work (validation, corrections, history), go to the server as before; with no connection that is a "no connection" result.

**Sync.** `SyncEngine` (one instance) sends the outbox one visit at a time, each visit's changes in order. The server makes each write safe to repeat, so a change sent again after a lost reply is not applied twice:
- open with the device's `visitId` and `visitDate` (the same ID again returns the same visit);
- record saves with `If-Match: <version>` (the same body again is accepted with no change; a different version is `409 visit_changed`);
- added extinguishers with the device's `extinguisherId` (the same ID again adds nothing);
- submit again with the same signatures and the same chosen signers is accepted (a request that leaves the technician's signature out matches the saved one that was used).

Outcomes: a success removes the row and stores the server's visit; no response stops the pass and keeps every row (`Waiting`); a refusal or a server error stops only that visit and the others go on (`Failed`). A refusal for good, a `4xx` other than a conflict, `401`, `408` or `429`, also parks the change (`refused`, with the server's message): later passes do not send it again (HIGH-005), while a `5xx`, `401`, `408` or `429` is tried again on the next pass; `visit_changed`, `visit_in_progress`, `visit_not_in_progress` or an extinguisher of another installation mark the visit in conflict (`Conflict`). The user then chooses "Manter a minha versão" (the queued saves are re-based on the server's versions and sent) or "Ver a versão do servidor" (after a confirmation, the visit's queued changes are dropped and the server's visit kept). A visit the server once had and no longer has is never dropped on its own: it stays `Failed` and can only be discarded after a confirmation that says the records will be lost.

**Refused signers.** A submission refused with `invalid_signer` (someone chosen can no longer sign) or `missing_signature` (no technician signature) would be refused the same way on a retry, so it is shown as `FailureReason.SIGNERS_REFUSED` with "Concluir de novo" (`SyncEngine.concludeAgain`): the visit goes back in progress on the device, with what was recorded and the customer's signature and name kept (the technician's drawn signature too, but only for the same user who submitted it, `submittedBy`), and the technician concludes it again and chooses who signs.

**Logout and user switch.** Each `local_visit` row records `opened_by`: the technician whose changes it holds (who opened it on the device, or first changed it there when nothing was queued). `SyncEngine` sends, re-bases, replaces or discards a visit only while that technician is the signed-in user (`signedInUserId`: the session's user, else `GET auth/me`); the other visits' changes stay queued and the state is `HeldForTechnician` ("N alterações aguardam o técnico que as registou"). With no known user nothing is sent (`Waiting`). The offline repository refuses every change while the signed-in user is unknown (`VisitError.USER_UNKNOWN`; nothing is queued or saved), and changes to a visit whose queued changes belong to another technician (`VisitError.OTHER_TECHNICIAN`). The user is stored with the session, so it is known after a restart with no connection. Logout always needs a connection (the server ends the session first, see Authentication) and is also blocked while changes are pending: `LogoutGuard` (used by `AccountViewModel` for "A minha conta" and by `ChangePasswordViewModel` for the forced change-password screen) reads the outbox (`PendingOfflineChanges.changes`: the signed-in technician's rows and the others', from `SyncEngine.pendingChanges`; always empty on iOS, the web, or with no offline database) and refuses logout while any row waits, whoever made it. The refusal (`LogoutBlockedDialog`) counts only the signed-in technician's changes; when rows of another technician wait it says so on its own line, never counting them as this user's. When online (the engine is not `Waiting`) and this technician has changes, it offers "Enviar agora", a sync pass, and closes by itself once the outbox is empty; offline it only says the changes must be sent first, so with no connection the technician cannot log out. When the outbox is empty, logout with no connection is refused too ("É preciso ligação à internet para terminar sessão"). Nothing is deleted on any logout path. Clearing the app's data (Android settings) deletes the database and loses the changes not yet sent; the technician must enter them again after the next login. The package and local visits are not yet scoped per user (follow-up). Visits saved by builds before `opened_by` existed are migrated with `opened_by = ''` (`1.sqm`, schema version 2): no user, so their queued changes are never sent under a guessed technician.

**Duplicates and conflict messages.** Adding an extinguisher on the device refuses a number or serial number already in the installation (the package's extinguishers and the visit's), as the server does. A queued add the server still refuses (`409 extinguisher_number_in_use` / `serial_number_in_use`) is `Failed` with `DUPLICATE_NUMBER` / `DUPLICATE_SERIAL` and offers a confirmed "Remover este extintor" (`removeAddedExtinguisher`), which drops only that add, its saves and the extinguisher in the local visit. It is refused (`RemoveAddedResult.REPLACES_ANOTHER`, message `sync_remove_added_replaces_another`) while another extinguisher of the visit names it as its replacement (`replacedById`) in the local visit or a queued save: removing it would leave that save refused for good (`invalid_replacement`). The visit then waits until the office fixes the duplicate in the registry and the technician retries. Each `Conflict` carries its `ConflictKind`, shown with its own message; the discard confirmations state how many queued changes they drop. `useServer` re-checks under the engine lock that the visit is still in conflict.

**When it runs.** `SyncScheduler` (Android) runs a pass when a network becomes available (also right after start when already online) and keeps a 15-minute WorkManager job (`SyncWorker`, needs a connection) while changes can be sent (`SyncEngine.sendableCount`: not those of a visit in conflict or with a refused change, which wait on the user). A pass with nothing it can send makes no request, not even `GET auth/me`: it reports the conflicts and refusals from the outbox alone (another technician's are held for them when the app knows the signed-in user), so a refused visit no longer wakes the server every 15 minutes (HIGH-005). "Enviar agora" and "Tentar novamente" on the sync screen, and "Enviar agora" in the logout refusal, run a pass at once that also sends the user's refused changes again (`syncOnce(retryRefused = true)`). Refused changes are also tried again by themselves at moments that reach the server anyway, in case the cause was fixed meanwhile (`SyncEngine.retryRefused`, only for refused changes of the user the app holds, otherwise no request): when the app opens (an activity created afresh, at once when online or else at the next available network) and after each package download (`OfflinePackageRefresher`). On the offline home, a visit concluded this month whose changes are refused or in conflict reads «Por resolver: veja "Sincronização"» (`OfflineVisitState.SUBMIT_REFUSED`) instead of "A enviar".

**Wiring.** `initKoin(config, tokenStorage, deviceSettings, extraModules)` (`deviceSettings`: the plain settings store, see `presentation/theme`): the Android app passes `offlineModule(context)` (driver, `FireBookDatabase`, `OfflineVisitStore`, `SyncEngine`, `SyncScheduler`, the notice, the offline `VisitsRepository`, and the view models of the card and the sync screens), which replaces the shared online `VisitsRepository`. iOS and the web pass nothing. `OfflineModuleTest` checks that the offline screens and the visit screens resolve their view models in that graph, with and without an offline database.

## Performance Requirements

### Target Response Times

- **Common operations:** < 2 seconds
- **List operations:** < 3 seconds with pagination
- **Search:** < 5 seconds across tens of thousands of items

### Pagination

Implement for all list endpoints:

```kotlin
interface MaintenanceRepository {
    suspend fun list(
        filters: MaintenanceFilters,
        page: Int = 1,
        pageSize: Int = 50
    ): PagedResult<MaintenanceVisit>
}
```

### Caching Strategy

- Cache readonly data (checklists, rejection criteria)
- Invalidate on updates
- Use StateFlow for UI state (automatic recomposition)

## Localization & Formatting

### Language
- All UI: Portuguese (Portugal)
- Resource strings in XML

### Date Format
```
dd/MM/yyyy
Example: 07/10/2026
```

### Timezone
- Default: Europe/Lisbon
- Configurable in admin panel
- Store all timestamps in UTC

## Security Implementation

### Authentication
- Session-based with expiration (configurable, suggest 1 hour)
- Refresh tokens for mobile (configurable, suggest 24 hours)
- HTTPS only

### Authorization
- Role-based access control (RBAC)
- Enforced at use case level (not just API/UI)

### Data Protection
- **In Transit:** HTTPS with TLS 1.3+
- **At Rest:** Encryption for sensitive fields in DB

### Device Security
- PIN/biometric lock on mobile
- Auto-lock after inactivity
- Secure credential storage

## Monitoring & Observability

### Logging
- Structured logs (JSON)
- No sensitive data in logs
- Log use case entry/exit for debugging

### Metrics
- API response times
- Sync success/failure rates
- Error rates by use case

## Build & Deployment

### Versioning
Use semantic versioning: `MAJOR.MINOR.PATCH`

### CI/CD Pipeline
Workflows in `.github/workflows/`. The repo is public, so CI/CD runs are kept to the deploys for now (2026-12-17): the test jobs stay in the workflows but do not run, and the tests are run locally before each PR. Each file says how to turn its tests back on.
- `ci.yml` (only when started by hand for now; before, every pull request into `develop` and every push to `develop`): the Android host tests (`:app:shared:testAndroidHostTest`) and the browser tests for both web targets (`wasmJsBrowserTest` and `jsBrowserTest`, headless Chrome preinstalled on the runner, `CHROME_BIN=/usr/bin/google-chrome`). Each job runs on its own runner.
- `deploy-staging.yml` (push to `develop`): its server test job is off for now (`if: false`). The Android stg build is sent to the Firebase App Distribution testers only when the push changes the Android app's inputs: `app/androidApp`, `app/shared`, `core`, the gradle files, or the workflow itself. The `changes` job checks this with `git diff` between the commits of the push, so docs-only, server-only, and web-only pushes do not rebuild or redistribute the APK. The staging server deploys on its own (Railway auto-deploy from `develop`).
- `deploy-web.yml` (push to `develop` when the web app's inputs change; production runs from `deploy-production.yml` or by hand).
- `deploy-production.yml` (push to `main`): deploys the production backend and web app. Its server test job, which the deploys waited for, is off for now (`if: false`), so they no longer wait for it.

iOS and desktop builds are not in the pipeline.

### Hosting (planned, FOUND-010)
The stg and prod environments run on Railway: the backend service, a PostgreSQL database, a bucket for photos and files (S3-compatible, see File storage and photos), and the web app's static files. GitHub Actions deploys `develop` to stg and `main` to prod after a manual approval. Settings and secrets are Railway variables (see Environments for the list), never committed.

The web app's files are served by nginx (`app/webApp/nginx.conf`). Most keep the same name in every release (`index.html`, `webApp.js`, `originWasmWebApp.js`, `composeResources/...`), so they are sent with `Cache-Control: no-cache`: the browser asks on every load and reuses its copy only when the ETag is unchanged (a 304). Without that header a browser guesses a freshness time from `Last-Modified` and may keep running the previous release for hours. The `.wasm` files are named after their content (a 20-character hash), so they are sent with `public, max-age=31536000, immutable`. After a deploy, a browser that already has the app picks up the new version on its next load.

**Stg can sleep (TECH-005).** The server has no timers or background jobs; only its connection pool talks to the database between requests. On stg, `DATABASE_MIN_IDLE=0` and `DATABASE_IDLE_TIMEOUT_MS=10000` close every connection about 10 to 40 seconds after the last request, and HikariCP's keepalive pings stop with them (it sends them only on idle connections). The server then sends nothing, so Railway's serverless mode can put it to sleep after its quiet period. The next request wakes it and may get a `502` or `503` from Railway's proxy while it starts: the apps try a read (`GET`) again up to 3 times, after 1, 2 and 4 seconds (`HttpRequestRetry` in `network/HttpClientFactory.kt`). Writes are not tried again, so a change is never applied twice; the offline outbox retries those itself. A request with no connection is not retried, so the offline fallback shows at once. Serverless has been on for the stg server since 2026-12-17. Prod keeps the defaults: a full pool and no sleep.

## Platform Foundations

Requirements for these items are in REQUIREMENTS_EN.md section 23. The build order is in ISSUES_TO_FIX.md ("Development Order"). Items marked "(proposal)" are technical choices not yet confirmed.

### Environments (dev, stg, prod)
- Three environments: `dev`, `stg`, `prod`. Each has its own backend configuration, database, Firebase project, and secrets;
- Environment values are never hardcoded; they come from per-environment configuration outside the repository;
- Promotion order is dev, then stg, then prod, with manual approval for prod (see CI/CD).
- The `Environment` enum (`core`, `config` package) is shared by the apps and the server. Its IDs are `dev`, `stg`, and `prod`.

**Server**
- `server/src/main/resources/application.conf` holds the defaults. Every value can be overridden by an environment variable:

| Variable | Purpose | Default |
|----------|---------|---------|
| `FIREBOOK_ENV` | Environment: `dev`, `stg`, or `prod` | None. The server refuses to start without it |
| `PORT` | HTTP port | `8080` (`8082` for local `:server:run`) |
| `LOG_LEVEL` | Root log level | `INFO` |
| `LOG_FORMAT` | `JSON` (one object per line) or `TEXT` (readable) | `JSON`. `./gradlew :server:run` sets `TEXT` |
| `DATABASE_URL` | PostgreSQL JDBC URL, e.g. `jdbc:postgresql://host:5432/firebook_stg` | None. Required |
| `DATABASE_USER` | Database user | None. Required |
| `DATABASE_PASSWORD` | Database password (secret) | Empty |
| `DATABASE_MAX_POOL_SIZE` | Maximum pooled connections | `10` |
| `DATABASE_MIN_IDLE` | Connections kept open while idle, `0` to `DATABASE_MAX_POOL_SIZE`. `0` lets every idle connection close, so an unused server sends nothing to the database and can sleep (stg serverless) | The pool size: the pool stays full |
| `DATABASE_IDLE_TIMEOUT_MS` | How long a connection above `DATABASE_MIN_IDLE` stays idle before it closes, at least `10000` | `600000` |
| `JWT_SECRET` | Secret that signs access tokens (secret), at least 32 characters, different per environment | None. Required |
| `ACCESS_TOKEN_MINUTES` | Access token lifetime | `60` |
| `REFRESH_TOKEN_HOURS` | Session lifetime without a refresh | `24` |
| `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD` | First administrator, created only when the database has no users | Not set |
| `BOOTSTRAP_ADMIN_NAME` | Name of that administrator | `Administrator` |
| `CORS_ALLOWED_ORIGINS` | Comma-separated web app origins allowed to call the API from a browser, for example `https://app.example.com`. No wildcards; HTTPS outside dev | Empty (browsers on other origins are refused). `./gradlew :server:run` sets `http://localhost:8081` |
| `REPORT_SERIES` | Code of the report numbering series. A new code starts a new series at 1 (see Maintenance reports) | `PROV` |
| `REPORT_SERIES_PREFIX` | Text that starts the printed number, e.g. `PROV` in `PROV 2026/0001` | `PROV` |
| `REPORT_SERIES_YEARLY` | `true` restarts the count each year | `true` |
| `REPORT_SERIES_OFFICIAL` | `true` once the numbering is the client's official one. Prod refuses to start unless it is `true` | `false` |

- `ServerConfig.from()` reads these settings at startup, and the server logs which environment it runs in;
- `./gradlew :server:run` sets `FIREBOOK_ENV=dev` and the local dev database settings unless they are already set;
- Secrets (database password, and later the JWT signing key) come only from environment variables and are never committed.

**Android**
- The `environment` flavor dimension has three flavors: `dev`, `stg`, and `prod`. Example tasks: `assembleDevDebug`, `assembleStgRelease`, `assembleProdRelease`;
- `dev` and `stg` get an application ID suffix (`.dev`, `.stg`) and a name suffix (`FireBook DEV`, `FireBook STG`), so all three can be installed side by side. `prod` uses `com.ricardofrango.firebook`;
- Each flavor sets `BuildConfig.FIREBOOK_ENVIRONMENT` and `BuildConfig.API_BASE_URL`. `FireBookApplication` turns them into an `AppConfig` and starts Koin with it;
- The backend address can be overridden with the Gradle property `firebook.<env>.apiBaseUrl`, for example `-Pfirebook.stg.apiBaseUrl=https://...`, or with the environment variable `FIREBOOK_<ENV>_API_BASE_URL` (for example `FIREBOOK_STG_API_BASE_URL`) in CI;
- Dev defaults to `http://<devHost>:8082`, where `devHost` is found at build time: `firebook.devHost` in `local.properties` if set; otherwise the first local network IPv4 address of this machine; otherwise `10.0.2.2` (the host as seen from the emulator). Phones on the same Wi-Fi and the emulator both reach the server this way. Rebuild the dev app when the machine's address changes;
- Only the dev flavor allows plain HTTP (`src/dev/res/xml/network_security_config.xml`). It allows it to any address, because the machine's address is not known in advance; stg and prod allow HTTPS only;
- Android 17: an app targeting SDK 37 cannot reach the local network without the runtime permission `ACCESS_LOCAL_NETWORK` ("Nearby devices"). Without it, requests to the dev server hang until they time out, with no error. Only the dev flavor declares it (`src/dev/AndroidManifest.xml`), and `MainActivity` asks for it at launch when the app declares it. If it was denied, allow it in the app's settings (Permissions, Nearby devices) or with `adb shell pm grant com.ricardofrango.firebook.dev android.permission.ACCESS_LOCAL_NETWORK`. Stg and prod reach their servers over the internet and do not ask for it.

**iOS**
- `app/iosApp/Configuration/Config.xcconfig` defines `FIREBOOK_ENVIRONMENT`, `FIREBOOK_API_BASE_URL`, and `FIREBOOK_BUNDLE_SUFFIX`. `Info.plist` exposes the first two, and `MainViewController` reads them into `AppConfig`;
- Local Xcode runs default to dev against `http://localhost:8082`, with bundle ID suffix `.dev`;
- Stg and prod builds override the values on the `xcodebuild` command line, for example `FIREBOOK_ENVIRONMENT=stg FIREBOOK_BUNDLE_SUFFIX=.stg FIREBOOK_API_BASE_URL=https://...`. Prod sets `FIREBOOK_BUNDLE_SUFFIX` to empty.

**Shared app code**
- `AppConfig` (`app/shared`, `config` package) holds the environment and the backend address. Outside dev, the address must use HTTPS;
- The stg and prod backend addresses are not decided yet and are empty for now. `AppConfig.isApiConfigured` is false until they are set;
- Non-prod builds show the environment name on screen;
**Web**
- The web build reads its environment from the Gradle property `firebook.web.environment` or the environment variable `FIREBOOK_WEB_ENV` (default `dev`), for example `-Pfirebook.web.environment=stg`;
- The backend address uses the same settings as Android: `firebook.<env>.apiBaseUrl` or `FIREBOOK_<ENV>_API_BASE_URL`. Dev defaults to `http://localhost:8082`;
- The values are written into a generated `WebBuildConfig` object, which `main.kt` turns into an `AppConfig`;
- The web dev server runs on port `8081`, because the local server uses `8082`.

### SQL database
- PostgreSQL, as already listed under Backend. A real instance runs in every environment;
- H2 is not used, including in tests. Server tests run against a real PostgreSQL started by Testcontainers (`postgres:18-alpine`), so Docker must be running for `./gradlew :server:test`. `TestDatabase` starts one container and creates a new empty database for each test;
- The schema is changed only through versioned Flyway migrations in `server/src/main/resources/db/migration`, named `V<n>__<description>.sql`. Applied migrations are never edited; a change always goes in a new file;
- The server applies pending migrations at startup, before it accepts requests. If a migration fails, the server does not start;
- Connections go through a HikariCP pool (`database/Database.kt`);
- **All server queries use the Exposed DSL** (`org.jetbrains.exposed`, `exposed-jdbc` and `exposed-java-time`). Values are always sent as bound parameters, never written into SQL text, which prevents SQL injection. Each table has an Exposed `Table` object next to its repository (for example `auth/data/AuthTables.kt`). Do not build SQL strings or use raw JDBC statements in application code; SQL text belongs only in Flyway migrations;
- Exposed only describes the tables. The schema is still created and changed only by Flyway migrations, so a new column needs both a migration and the matching `Table` change;
- `GET /health` returns `200 OK` when the database answers and `503` when it does not, so each deployment can be checked;
- Each environment has its own database. Data is never shared between dev, stg, and prod;
- Local dev database: `docker compose up -d` starts PostgreSQL with database `firebook_dev`, user `firebook`, password `firebook`. These values are the defaults of `./gradlew :server:run` and are only for local development.

### Authentication and sessions
Implemented in FOUND-003: the server in `server/.../auth`, the apps in `app/shared` (`auth` and `presentation`).

**Endpoints** (bodies in `core`, `auth/api/AuthApi.kt`, shared with the apps):

| Endpoint | Sign-in required | Result |
|----------|------------------|--------|
| `POST /auth/login` | No | `200` tokens and user; `401 invalid_credentials`; `429 too_many_attempts` |
| `POST /auth/refresh` | No | `200` new tokens; `401 invalid_refresh_token` |
| `POST /auth/logout` | Yes | `204`, ends the current session only |
| `GET /auth/me` | Yes (works with a temporary password) | `200` the signed-in user (`UserResponse`): `role`, `roles`, `mustChangePassword`, `hasSignature`, `signature` (their saved signature, or null). Login and refresh return the same object |
| `PUT /auth/me/signature` `{signature}` | Yes | `204`, saves or replaces the user's own signature; `403 password_change_required` with a temporary password (the administrator who gave it knows it, and could sign as the user); `400 missing_signature` (blank), `signature_too_long` (more than 200000 characters) |
| `POST /auth/change-password` | Yes (works with a temporary password) | `204`; `400 wrong_password`, `invalid_password` (not 12 to 256 characters), `same_password`. Ends the user's other sessions |

Errors always use the JSON body `{"code": ..., "message": ...}`. Malformed bodies give `400 invalid_request`.

**Tokens and sessions**
- Login opens a session row in `sessions` and returns an access token and a refresh token;
- The access token is a JWT signed with HS256 using `JWT_SECRET`. Claims: `sub` (user ID), `sid` (session ID), `roles` (the user's profile ids, in the order of `Role`), `role` (one of them, for older code, see `legacyRole` under Profiles below), `iss`, `aud`, `iat`, `exp`. It lasts 60 minutes by default and is sent as `Authorization: Bearer <token>`;
- On every authenticated request the server also checks that the session is active and the user is active. Logout, expiry, or deactivating a user therefore takes effect at once, before the access token expires. The profiles are read from the database, not from the token, so a profile change applies to existing sessions and a token issued with only the `role` claim stays valid until it expires;
- The refresh token is `<session id>.<random secret>`. Only a SHA-256 hash of the secret is stored. Each refresh token works once: a refresh returns a new pair and extends the session by 24 hours (default). Presenting an already-used refresh token revokes the whole session, because it may have been stolen;
- Sessions are never deleted, so they remain available for traceability (REQUIREMENTS section 23.4).

**Passwords and login rules**
- Passwords are stored as salted bcrypt hashes (cost 12). Passwords longer than bcrypt's 72-byte limit are pre-hashed with SHA-512 so no characters are ignored;
- Emails are matched without case or surrounding whitespace; passwords are case-sensitive;
- Unknown email, wrong password, and inactive account all return the same `invalid_credentials` error, and take about the same time, so callers cannot tell which emails exist;
- After 5 failed attempts for an email within 15 minutes, login for that email returns `429` until older failures leave the window. A successful login clears the count.

**Profiles (roles)**
- `Role` (`core`, `auth/Role.kt`) has five profiles: `administrator`, `coordinator_technician`, `technician_in_charge`, `maintenance_technician`, `administrative` (REQUIREMENTS section 3). A user holds at least one and can hold several (table `user_roles`); what they may do is the union of what each profile allows;
- `technician_in_charge` ("Técnico responsável") has every permission of the coordinator. Where this document says that coordinators may do something, the technician in charge may too. It signs the report's Termo and needs a NIF (see User management);
- The API returns `roles` and also `role`, for app versions that know one profile: the first of them in the order of `Role`, with `technician_in_charge` sent as `coordinator_technician` (the same permissions), because apps from before that profile cannot read it and login, refresh and the lists would fail. `legacyRole` (server, `auth/domain/User.kt`) decides it everywhere, the token's `role` claim included. New apps read `roles`, also in `GET /technicians`;
- Routes are limited to profiles with `withRoles(...)` inside `authenticate { }`: holding any of them is enough. Other signed-in users get `403 forbidden`. The apps decide what to show the same way (`AuthUser.holdsAny`, with the sets in `auth/domain/AuthUser.kt`);
- Every feature route goes inside `withRoles`, which also refuses users who still have a temporary password (`403 password_change_required`). Only `GET /auth/me`, `/auth/change-password`, and `/auth/logout` work for them; `PUT /auth/me/signature` is outside `withRoles` and refuses them itself.

**First administrator**
- When the database has no users, the server creates an administrator from `BOOTSTRAP_ADMIN_EMAIL` and `BOOTSTRAP_ADMIN_PASSWORD` (at least 12 characters). Once any user exists, these settings are ignored;
- `./gradlew :server:run` uses `admin@firebook.dev` / `firebook-dev-admin` and a dev-only `JWT_SECRET`. Stg and prod must set their own values.

**Apps (Android, iOS, web)**
- `LoginUseCase` checks that email and password are filled in and that the email is valid before calling the server. The email is trimmed; the password is sent exactly as typed;
- After login the tokens are kept by `TokenStorage`, one implementation per platform:

| Platform | Storage |
|----------|---------|
| Android | `KeystoreTokenStorage`: AES-GCM key in the Android Keystore; only the encrypted tokens are written to app-private preferences. App backup is off (`allowBackup="false"`) |
| iOS | `KeychainTokenStorage`: Keychain item, readable only on this device after first unlock |
| Web | `BrowserTokenStorage`: browser session storage. Survives a reload, removed when the tab closes |

- The HTTP client (`network/HttpClientFactory.kt`, Ktor) sends the access token on every request. On a `401` it refreshes once and retries. If the server rejects the refresh token, the session is cleared and the app returns to login. A network failure during a refresh keeps the session, so being offline does not sign the user out. Timeouts: 15 s to connect and 30 s without data (`HttpTimeout`); a photo upload sets its own 120 s idle timeout;
- `App()` shows login when there is no session and the home screen otherwise. When the session ends, the screen history is cleared so no data of the old session remains;
- Logout needs a connection: it calls `POST /auth/logout` and removes the stored session from the device only once the server has ended it (`204`, or a `401` after the server already rejected the refresh). With no connection, or when the server fails, the session stays and the app says that a connection is needed to sign out (`LogoutResult`, `LogoutGuard.error`, `LogoutErrorDialog`). Android also refuses logout while offline changes wait on the device (see Offline visits, Logout and user switch). A later server step will clear the device's own data at logout (push tokens);
- The signed-in user is stored with the tokens (`SessionTokens.user`, a `StoredUser`: ID, name, profiles (`roles`, and `role` for older builds), whether the password must be changed, the saved signature, and the email, which the change password screen needs to update the saved password) and restored when the app starts, so after a restart with no connection the app knows who is signed in (menus, "Iniciar manutenção", the offline owner check). The server's answer (`GET /auth/me`, login, a password change) replaces it; a refresh keeps it with the new tokens; profiles this build does not know are left out, and with none left the user is not restored;
- Tokens are never logged (`SessionTokens.toString()` hides them).

**Still open**
- Web: browsers have no Keystore or Keychain, so a script injected into the page could read the tokens in session storage. Before the web app goes to prod, the refresh token should move to an `HttpOnly`, `Secure`, `SameSite=Strict` cookie set by the server (TECH-004);
- Forgot password is FOUND-005. It will use a single-use reset token with an expiry time, stored hashed. The delivery provider (email or SMS) depends on REQUIREMENTS section 21, item 9;
- Save login in the password manager (FOUND-009, REQUIREMENTS section 23.1). Done on Android: after `LoginUseCase` succeeds (with the user's own password, not a temporary one), and after a password change on the change password screen (email of the signed-in user), the view models call `PasswordSaveRequests.offer`, and `PasswordSaveHost` at the root of `App()` hands it to the platform's `PasswordSaver`. The host sits at the root because the login and forced change screens close as soon as the session changes. Filling in from a saved login is done on Android (`rememberPasswordSuggester`, [#28](https://github.com/ricardofrango/FireBook/pull/28)) and in Chromium-based browsers on the web. The web uses `navigator.credentials.store` (saves after login and after a password change) and `navigator.credentials.get` with `password: true` (fills the login screen) in `credentials/WebCredentials.kt`; the `PasswordCredential` objects are built with JavaScript because kotlin-wrappers does not declare them. Other browsers do nothing. On the login screen, text that arrives in one field all at once with the other field filled signs in at once as a saved login (a keyboard suggestion on Android and iOS), which skips the save offer; `wholeValueInputIsSavedLogin` is false on the web, where that would be a paste or the browser's autofill, so those wait for the "Entrar" button and are offered for saving. Still open: iOS. The original plan follows. The request goes through an `expect`/`actual` (or Koin-provided) `CredentialSaver` called from the login flow, so `LoginViewModel` stays testable with a fake. Never save after a failed login, never block or delay sign-in on it, and ignore a refusal or error. The password is held only as long as the save request needs it; the app keeps only its tokens. Per platform:
  - Android: Credential Manager (`androidx.credentials`): `CreatePasswordRequest` after login, `GetCredentialRequest` with `GetPasswordOption` on the login screen. Mark the fields for autofill (`ContentType.Username` and `ContentType.Password` semantics in Compose). To share logins with the website, publish `/.well-known/assetlinks.json` on the web domain;
  - iOS: Password AutoFill and iCloud Keychain. The fields need the username and password content types for AutoFill to recognise them, which needs checking in Compose Multiplatform on iOS. Saving to the website's entry needs the Associated Domains entitlement (`webcredentials:<domain>`) and `/.well-known/apple-app-site-association` on the web domain;
  - Web: the Compose web app draws to a canvas, so the browser's password manager does not see real form fields. Options: the Credential Management API (`navigator.credentials.store` with a `PasswordCredential`, Chromium browsers only), or a hidden HTML form with `autocomplete="username"` and `autocomplete="current-password"` that is submitted alongside the login. Decided: the Credential Management API, in Chromium-based browsers (see the note above);
  - The linking files need the stg and prod domains, which are not decided yet.

### User management
MVP-001, REQUIREMENTS sections 3.1 and 23.1. Server in `server/.../users` (use cases and routes) and `auth` (`ChangePasswordUseCase`); bodies in `core`, `users/api/UsersApi.kt`.

**Endpoints** (administrators only, through `withRoles(Role.ADMINISTRATOR)`):

| Endpoint | Result |
|----------|--------|
| `GET /users` | `200` every user (active or not), ordered by name |
| `POST /users` | `201` the user and a temporary password; `400 invalid_email`, `invalid_name`, `invalid_tax_number`, `invalid_request` (no profile); `409 email_in_use` |
| `PUT /users/{id}` | `200` the user; `400 invalid_email`, `invalid_name`, `invalid_tax_number`, `invalid_request` (no profile); `404 not_found`; `409 email_in_use`, `own_account`, `last_administrator` |
| `POST /users/{id}/reset-password` | `200` the user and a new temporary password; `404 not_found`; `409 own_account` |

**Profiles, NIF and signature**
- Requests send `roles` (at least one). A request with only `role` (an older app) is read as a one-profile set; on an update, if it is the `role` the server sends for that user, all their profiles are kept, and any other replaces them (so an older app editing a technician in charge, which it sees as a coordinator, changes neither the profile nor the NIF);
- `nif` is optional, except for a user holding `technician_in_charge`; when given it must pass the Portuguese check digit (`400 invalid_tax_number`, also when required and missing). On an update, a missing `nif` keeps the current one and an empty one clears it. `ManagedUserResponse` returns it;
- A user's saved signature (SVG path data, 600×200 box) is set only by that user (`PUT /auth/me/signature`); no `/users` route reads or changes it;
- `GET /signers` (every profile) returns `techniciansInCharge` and `coordinators`: the active users holding that profile with a saved signature, by name, each with `id`, `name`, and `signature`. A user holding both profiles is in both lists.

**Tables**: migration `V12__technician_in_charge_and_signatures.sql` adds `users.nif`, `users.signature`, the `technician_in_charge` profile, and `maintenance_visits.technician_in_charge_id` and `coordinator_id`. `V13__user_roles.sql` creates `user_roles` (`user_id`, `role`, one row per profile), copies each user's profile into it, and drops `users.role`.

**Before deploying V13**: back up the database. The migration drops `users.role`, so the previous server build cannot be redeployed after it (going back means restoring the backup).

**Rules**
- New users and password resets get a temporary password: 16 characters from an alphabet without look-alikes (`SecurePasswordGenerator`). It is returned once, in that response only, and only its bcrypt hash is stored. Bodies are never logged (see Session ID header and API logs), so it does not reach the logs. There is no email provider yet (REQUIREMENTS section 21, item 9), so the administrator hands it over;
- `users.must_change_password` (migration `V3__user_management.sql`) is true while the user has a temporary password. Login and `GET /auth/me` return it as `mustChangePassword`, and the apps must then show the change password screen. Feature routes refuse the user until they change it;
- Emails are trimmed, lowercased, unique regardless of case, and must look like `x@y.z` (the same check as the apps). Names are trimmed, 1 to 100 characters;
- Administrators cannot change their own profiles, deactivate themselves, or reset their own password (they use `POST /auth/change-password`). The last active administrator cannot lose the administrator profile or be deactivated;
- Deactivating a user or resetting their password ends all their sessions at once. A profile change applies at once too, because every request reads the profiles from the database;
- Changing a password ends the user's other sessions; the session that made the change stays signed in;
- Users are never deleted, only deactivated, so their sessions and future records keep pointing to them (REQUIREMENTS section 23.4);
- Who did what is in the request logs (user, session, method, path). A dedicated audit history (REQUIREMENTS section 9) comes with the audit feature.

**Apps** (`app/shared`, packages `users`, `presentation/users`, `presentation/userform`, `presentation/changepassword`, `presentation/main`), following the Claude Design screens:
- Navigation: `App()` shows one of three parts, each with its own navigation and ViewModel store that is cleared when the part closes: signed out (login), password change required (the forced change password screen, no navigation), and signed in (`MainShell`). `AppViewModel` decides from the session and the signed-in user (`AuthRepository.signedInUser`, kept by `SessionStore` with the stored session, restored at start and cleared with the session);
- `MainShell` is the signed-in navigation: a bottom bar on phones and a rail on wide screens, with "Início" and, for administrators, "Utilizadores". It provides `LocalWideLayout` so screens inside it pick their layout from the window width;
- "Utilizadores": the list with search (name or email) and a profile filter; a table on wide screens. The form has a checkbox per profile and a NIF field ("obrigatório para técnico responsável" when that profile is ticked). "Novo utilizador" and tapping a user open the form: full screen on phones, a 480dp side panel over the list on wide screens. The form shares the list's ViewModel (from the list's back stack entry) to show it behind the panel and reload it after a change;
- Deactivating a user and resetting a password ask for confirmation first. After creating a user or resetting a password, the temporary password is shown once, in groups of four, with "Copiar";
- Editing your own account locks the profiles and the active switch, with a hint, and hides "Repor palavra-passe" (the server refuses it);
- Change password: forced after a login with a temporary password (brand panel on wide screens, only "Terminar sessão"); voluntary from "Alterar palavra-passe" in "A minha conta";
- The server stays the authority: the apps check the same rules first (required fields, email format, 12 characters, confirmation) so errors show without a round trip.

### Customers and installations
MVP-002, REQUIREMENTS sections 4.2 and 4.3. Server in `server/.../customers` (domain, data, routes); bodies and the status and periodicity enums in `core`, `customers/`.

**Tables** (migration `V4__customers_and_installations.sql`): `customers`, `customer_contacts` (additional contacts, in order, replaced as a whole on each edit), and `installations`. Nothing is ever deleted: customers become inactive or blocked, installations inactive. Every row records who created and last changed it (`created_by`, `updated_by`).

**Endpoints**

| Endpoint | Profiles | Result |
|----------|----------|--------|
| `GET /customers?query=&status=&limit=&offset=` | All | `200` a page in name order (`limit` default 50, at most 200) with the total; `query` matches name, number, tax number, or billing city, ignoring case |
| `GET /customers/{id}` | All | `200` the customer with additional contacts and installations; `404 not_found` |
| `POST /customers` | Administrator, coordinator, administrative | `201` the customer; `400` (see below); `409 customer_number_in_use` |
| `PUT /customers/{id}` | Administrator, coordinator, administrative | `200` the customer; `400`; `404`; `409 customer_number_in_use` |
| `POST /customers/{id}/installations` | Administrator, coordinator, administrative | `201` the installation; `400`; `404` |
| `GET /installations?query=` | All | `200` up to 20 active installations whose name, or customer name or number, contains `query`, with the customer: the destinations of an extinguisher transfer. No `query`: empty list |
| `GET /installations/{id}` | All | `200` the installation with its customer and usual technician; `404` |
| `PUT /installations/{id}` | Administrator, coordinator, administrative | `200` the installation; `400`; `404` |
| `GET /technicians` | All | `200` active coordinators, technicians in charge, and maintenance technicians, for an installation's usual technician |

Maintenance technicians only read (REQUIREMENTS section 3.3); writes answer `403 forbidden`.

**Rules**
- Text is trimmed and blank optional fields are stored as empty. Name and number are required; most fields allow 200 characters, notes and access instructions 4000 (`400 text_too_long`);
- The customer number is typed by the office and unique regardless of case (decision 19 in REQUIREMENTS section 21);
- Tax number (NIF): optional; when given, nine digits with a valid check digit (`400 invalid_tax_number`). Only Portuguese numbers for now (decision 22). Foreign numbers, if needed later, would be accepted with a country prefix and a basic format check, keeping the NIF check for Portuguese ones;
- Postal codes are Portuguese, `0000-000` (`400 invalid_postal_code`); emails are lowercased and checked like user emails (`400 invalid_email`); each additional contact needs a name (`400 invalid_contact`);
- Customer status: `active`, `inactive`, or `blocked`. Blocked means an outstanding payment (decision 20): maintenance stays scheduled and visible, the apps show a notice on the customer and on each of its installations (`BlockedCustomerNotice`; installation responses carry the customer's status), and the technician tells the customer the maintenance waits for the payment;
- Consents: report by email and data processing (decision 21). The office records them in the customer form for now. Once signatures exist (FEAT-004), the consent the customer signs on site is stored as its own record, separate from the report signature, and becomes the source of these values;
- ERP: the customer number is the ERP's number (decision 19) and the key a future ERP integration (FEAT-006) matches on. The integration will be a separate adapter that calls the same use cases (`CreateCustomerUseCase`, `UpdateCustomerUseCase`) or a batch endpoint, so the domain and the apps do not depend on the ERP's format;
- Installations: coordinates both or neither, in range (`400 invalid_coordinates`); planned month 1 to 12 (`400 invalid_month`); periodicity `annual` (default), `semiannual`, `quarterly`, or `monthly`; the usual technician must be an active coordinator, technician in charge, or maintenance technician (`400 invalid_technician`), except that an installation keeps its current one after that user is deactivated;
- Search treats `%`, `_`, and quotes as plain text; values are always bound parameters.

**Apps** (`app/shared`, packages `customers`, `presentation/customers`, `customer`, `customerform`, `installation`, `installationform`), from the Claude Design screens:
- "Clientes" is a section of the navigation for every profile. `AppUiState.SignedIn.canManageCustomers` (administrators, coordinators, administrative staff) shows "Novo cliente", "Editar cliente", "Nova instalação", "Editar instalação", and the administrative notes; maintenance technicians see the rest read-only;
- List: search by name, number, NIF, or city (sent to the server 300ms after typing stops) and a status filter; a table on wide screens;
- Customer details: billing address, contacts (phone and email open the dialer and the email app), sending preferences, notes, installations, and who created and last changed it. Phones: one column; wide screens: two columns with the installations below;
- Installation details: link to the customer, location with "Abrir no mapa" (Google Maps), access, site contact, maintenance (periodicity, planned month, usual technician), technical notes, and a placeholder for the extinguishers;
- Forms (`FormSheet`): full screen on phones, a side panel over the page behind on wide screens. The typed values live in the ViewModel. The apps check the same rules as the server (shared `isValidPortugueseTaxNumber` and `isValidPostalCode` in `core`). Coordinates are one field, "41.2352, -8.6204". Making a customer inactive or blocked asks for confirmation. A new customer opens its details after saving;
- Navigation sections ("Início", "Clientes", "Planeamento", "Utilizadores") always open on their first screen; a section does not keep the screens opened in it before. On the web each screen has its own address, the route's serial name ("#clientes", "#cliente/<id>", "#planeamento?view=month"), the browser's back button goes back a screen, and opening or reloading an address opens that screen (`BindBrowserNavigation`, on `bindToBrowserNavigation` of the navigation library, experimental). A form opened by its address without the screen behind it goes back instead (`rememberEntry`, `GoBack`). After a reload, the current screen is in the browser history twice;
- Edit is a pencil at the top right (`EditIconButton`, Material guidelines): in the toolbar on phones (`DetailsTopBar` actions), at the right of the page header on wide screens. Actions on phones are floating buttons ("Novo cliente", "Novo extintor", "Mais ações"); screens without a tab bar (details, the extinguisher list) pad their whole layout by the system navigation bar inset (`WindowInsets.navigationBars`), so nothing sits under the Android navigation buttons;
- Lists and details reload quietly when shown again (`RefreshOnReturn`), so changes made in a form or a status dialog appear when going back. It keeps whether the screen was already shown with `rememberSaveable`, because leaving a screen removes it from composition and `remember` would start over;
- Dates are shown as dd/mm/yyyy in Portuguese time (`formatDate`, without a date library);
- Differences from the design: "Tipo de cliente" and "Nome comercial" are not in REQUIREMENTS section 4.2 and are left out; "Última/Próxima manutenção" have no data until maintenance visits exist, so the planned month is shown instead; the blocked notice is not in the design yet and follows the tertiary-container style of the blocked chip.

### Extinguisher registry
MVP-003, REQUIREMENTS section 4.4. Server in `server/.../extinguishers` (domain, data, routes); bodies and the agent, unit, status, and due enums in `core`, `extinguishers/`.

**Tables** (migration `V5__extinguishers.sql`): `extinguishers`, one row per physical extinguisher, never deleted, and `extinguisher_events`, every registry change (removed, reactivated, scrapped, replaced, transferred) with the reason, the installations involved, the other extinguisher of a replacement, and who did it and when. Database indexes enforce the uniqueness rules below, so a race between two saves cannot break them.

**Endpoints**

| Endpoint | Profiles | Result |
|----------|----------|--------|
| `GET /installations/{id}/extinguishers?query=&filter=` | All | `200` the extinguishers in the installation in number order ("2" before "10"), then those transferred out of it; `query` matches number, serial number, or brand; `filter` is `all` (default), `active`, or `out_of_service`; `404` |
| `POST /installations/{id}/extinguishers` | Administrator, coordinator | `201` the extinguisher, active; `400`; `404`; `409` |
| `GET /extinguishers/{id}` | All | `200` the extinguisher with its installation and customer, replacement links, latest registry change (`lastEvent`), the change that set a removed or scrapped status (`statusEvent`, so the reason stays visible after a later transfer), next due dates, and who created and changed it; `404` |
| `PUT /extinguishers/{id}` | Administrator, coordinator | `200`; `400`; `404`; `409`. Changes the typed fields only, not the installation, status, or links |
| `POST /extinguishers/{id}/remove` `{reason?}` | Administrator, coordinator | Active → removed temporarily |
| `POST /extinguishers/{id}/reactivate` | Administrator, coordinator | Removed → active |
| `POST /extinguishers/{id}/scrap` `{reason}` | Administrator, coordinator | Active or removed → scrapped, for good; reason required (`400 missing_reason`) |
| `POST /extinguishers/{id}/replace` `{replacementId}` | Administrator, coordinator | Active or removed → replaced; the replacement must be another active extinguisher of the same installation that does not already replace one (`400 invalid_replacement`). Both are linked ("Substitui" / "Substituído por") |
| `POST /extinguishers/{id}/transfer` `{installationId}` | Administrator, coordinator | Moves an active or removed extinguisher, with its history and status, to another active installation (`400 invalid_destination`); its number must be free there (`409 extinguisher_number_in_use`) |

Registry changes answer `200` with the changed extinguisher, `404`, or `409 invalid_status_change` when the change does not apply to its status. Other profiles read; writes answer `403 forbidden`.

**Rules**
- Status: `active`, `removed`, `replaced`, `scrapped`, stored on the extinguisher. `transferred` is not stored: the extinguisher moves and keeps its status, and the installation it left lists it as `transferred`, with the destination, from the transfer event;
- Identification number: required, at most 20 characters, unique among the installation's active and removed extinguishers, ignoring case (`409 extinguisher_number_in_use`). It is freed when the extinguisher is replaced, scrapped, or transferred, since the new one often takes its place. Serial number: optional, unique across all extinguishers, ignoring case (`409 serial_number_in_use`);
- Type / agent: `powder_abc`, `powder_bc`, `co2`, `water`, `water_additive`, `foam`, or `other` with a description (`400 missing_agent_description`). Capacity with its unit, `kg` or `l`, or neither; capacity, pressure, tare, nominal charge, and expected weight are positive and within limits (`400 invalid_measure`);
- Dates are ISO calendar dates, not in the future (`400 invalid_date`, REQUIREMENTS section 13); the last hydraulic test and the last charge cannot be before the manufacturing date (`400 date_before_manufacture`). "Today" is the date in Lisbon;
- Next due: the hydraulic test counts from the last one, or the manufacturing date; the charge from the last one, or the date it entered service, or the manufacturing date. Intervals come from `application.conf` (`firebook.extinguishers`, defaults: hydraulic test every 10 years, charge every 5 years, warn 90 days ahead; environment variables `EXTINGUISHER_HYDRAULIC_TEST_YEARS`, `EXTINGUISHER_CHARGE_YEARS`, `EXTINGUISHER_DUE_WARNING_DAYS`). Each date comes with `ok`, `due_soon`, `overdue`, or `unknown` (missing dates). These are placeholders until the rule sets of section 6.2 (decision 13);
- The defaults in decision 23 (who manages, uniqueness, types, transfers) are to confirm with the client.

**Apps** (`app/shared`, packages `extinguishers`, `presentation/extinguishers`, `extinguisher`, `extinguisherform`), from the Claude Design screens:
- `AppUiState.SignedIn.canManageExtinguishers` (administrators and coordinators) shows "Novo extintor", "Editar extintor", and "Mais ações"; everyone else reads;
- Installation details: "Extintores (n)" with the first three, "Novo extintor", and a link to the list. The count leaves out extinguishers transferred out. Rows end with ">" as they open the extinguisher;
- Links between related screens (installation → customer, extinguisher → installation) always open a new screen, so "back" retraces every step;
- List: search by number, serial number, or brand (sent 300ms after typing stops), a filter (all, active, out of service), and the count; a table on wide screens with the next hydraulic test. Warnings ("Prova hidráulica a vencer", "Carregamento vencido") show for active extinguishers;
- Details: status with its icon, installation link, reason of removal or scrapping, transfer destination, identification, characteristics, dates with "Em dia", "A vencer em …", or "Vencido", location, replacement links, notes, and placeholders for photos (MVP-005); the history of validated visits is MVP-010. Phones: "Mais ações" is a floating button at the bottom right; wide screens: two columns, with "Mais ações" next to the edit pencil;
- "Mais ações" (bottom sheet on phones, menu on wide screens) offers what the status allows: active → remove, replace, transfer, scrap; removed → reactivate, transfer, scrap; replaced and scrapped → nothing. Remove asks an optional reason (bottom sheet on phones), scrap a required one, reactivate a confirmation; replace and transfer choose from a searchable list (full screen on phones, a dialog on wide screens). "Criar novo extintor" in replace opens the form, and the new extinguisher replaces the old one once saved (if that step fails, saving again only retries it);
- Form (`FormSheet`): identification, characteristics ("Outro" asks for a description), dates, location (a new extinguisher starts with the installation's building, block, floor, and zone), and permanent notes. Numbers take a comma or a point; dates are only picked in a calendar that does not offer future days, never typed, and an "×" empties an optional date (`DateField`). The app checks every field like the server and shows all wrong fields at once;
- Dates without a date library: `CalendarDate` (ISO and dd/mm/aaaa, day in Portugal), which `formatDate` now uses too.

### Maintenance planning
MVP-006, REQUIREMENTS sections 5.1 to 5.3 and 12.2. Server in `server/.../planning` (domain, data, routes); bodies and the status, alert, and view enums in `core`, `planning/`.

**Data**: migration `V6__installation_last_maintenance.sql` adds `installations.last_maintenance_on`, typed by the office (`lastMaintenanceOn` in the installation request; not in the future, `400 invalid_date`) until maintenance visits are recorded in the application. Installation responses also carry `nextMaintenance` (`month` "2027-09" or null, and `status`).

**Rules** (`MaintenanceSchedule`; decision 25, to confirm):
- The plan of an installation is its planned month, then every periodicity (annual 12 months, semiannual 6, quarterly 3, monthly 1);
- With a last maintenance and a planned month, the next is the first month of the plan at least half a period after the last one, so a maintenance done a little early or late does not move the plan (annual in September, done in August or November 2026 → September 2027). With a last maintenance and no planned month: its month plus the periodicity. With only a planned month: the first month of the plan from the current month. With neither: unscheduled;
- Status: `due` (this month), `overdue` (its month has passed), `scheduled`, or `unscheduled`. An overdue installation is listed only as overdue, not in later months;
- Alerts: `before` with the nearest configured number of days before the first day of the due month (`firebook.planning.alertDaysBefore`, default "60,30", environment variable `PLANNING_ALERT_DAYS_BEFORE`), `month` from that day, `deadline` on its last day, `overdue` after it;
- Planned: active installations of customers that are not inactive; blocked customers stay planned, with their status in each entry. Dates are in Lisbon.

**Endpoints** (every profile)

| Endpoint | Result |
|----------|--------|
| `GET /planning?view=month\|overdue\|unscheduled&year=&month=&query=&city=&municipality=&technician=` | `200` the installations due in the month (default the current one; every periodicity after the next one too), those overdue (oldest first), or those unscheduled, each with customer, address, usual technician, last and next maintenance, alert, and active extinguishers. `query` matches customer name or number and installation name; `city` and `municipality` match exactly, ignoring case; `technician` is a user ID or `none`. With `counts` (how many each view has, same filters) and the `cities` and `municipalities` of the planned installations, for the filters. `400 invalid_request` for an unknown view, month, year, or technician |
| `GET /planning/summary?technician=` | `200` the current month's counts (due, overdue, unscheduled, extinguishers with a hydraulic test or charge due soon or overdue) and the installations with an alert, most urgent first |
| `GET /planning/extinguishers?view=due_soon\|overdue&technician=` | `200` "Extintores a vencer": active extinguishers of planned installations whose hydraulic test or charge is due soon (`due_soon`, default) or overdue (`overdue`: either one overdue, so none is in both), earliest first, with both counts |

Not yet: exports (PDF, CSV, Excel), priority and equipment type filters, and the statuses that need maintenance visits.

**Apps** (`app/shared`, packages `planning`, `presentation/home`, `planning`, `dueextinguishers`, `account`), from the Claude Design screens:
- "Início" is the dashboard: this month's counts (each card opens its list), and the alerts, most urgent first, with the alert legend's tags ("A 60 dias", "A 30 dias" in amber, "Mês da manutenção", "Prazo hoje", "Em atraso"). Technicians (coordinators, technicians in charge, and maintenance technicians) see "As minhas" by default and can switch to "Todas";
- "Planeamento" is a navigation section for every profile: month selector with "Este mês", "Do mês", "Em atraso", and "Por agendar" with their counts, search, and city, municipality, and technician filters (a bottom sheet on phones, inline on wide screens); rows open the installation. "Exportar" shows "Ainda não implementado." until exports exist;
- "Extintores a vencer", from the dashboard: "A vencer" and "Vencidos", "As minhas" for technicians; rows open the extinguisher;
- Installation details show the last and next maintenance with its tag; the form has "Última manutenção" as a calendar field (`DateField`), not in the future;
- The user's initials (`AccountButton`) open "A minha conta" (`AccountScreen`, route `conta`; one column with a back bar on phones, two columns beside the rail on wide screens). The avatar is in the home toolbar on phones and at the bottom of the rail on wide screens. The screen shows the name, email and every profile ("Estes dados são alterados por um administrador."); "Assinatura" (the signature kept with the session, so it shows offline; closing the full-screen pad saves the drawing, which needs a connection; a failed save keeps the drawing for "Tentar novamente"; leaving the screen clears its banners and an unsaved drawing); "Segurança" → "Alterar palavra-passe"; "Dados offline" for users holding a technician profile, on Android only ("Atualizado há N minutos/horas/dias", the signed-in technician's changes waiting with a link to "Alterações pendentes" and a line when another technician's wait too, "Atualizar dados offline": the same `PrepareViewModel` as the home card, counts from `PendingOfflineChanges`); "Aparência" (Sistema / Claro / Escuro, see `presentation/theme`); "Sobre" (the version, from `AppConfig.appVersion`: the `firebook.versionName` Gradle property with the CI build number for Android and the web, iOS's bundle version; and the environment); and "Terminar sessão", with the same `LogoutGuard` refusal as before. One `AccountViewModel`, created by the navigation, serves the avatar, the screen and the logout dialogs. The old "A minha assinatura" screen and route are gone. The home screen still loads the signed-in user, which gives the avatar its name after a restart;
- Months without a date library: `CalendarMonth`.

### File storage and photos
MVP-005, REQUIREMENTS section 4.4. Storage in `server/.../storage`; photos in `server/.../extinguishers` (domain `Photos.kt`, data `PostgresPhotoRepository`, routes); `PhotoKind` and `PhotoDto` in `core`.

**Storage** (`FileStorage`): `put`, `get`, and `delete` by key, such as `extinguishers/<id>/equipment/<photo id>.jpg`. Two implementations, chosen by `STORAGE_TYPE`:
- `s3` (default; required outside dev): `S3FileStorage`, the AWS SDK with the URL connection client, for any S3-compatible bucket. Railway buckets: set `STORAGE_S3_ENDPOINT`, `STORAGE_S3_BUCKET`, `STORAGE_S3_ACCESS_KEY_ID`, and `STORAGE_S3_SECRET_ACCESS_KEY` from the bucket's credentials (`STORAGE_S3_REGION` defaults to `auto`, `STORAGE_S3_PATH_STYLE` to `true`). The server fails at startup if one is missing, and the startup log names the bucket but never the keys;
- `local`: `LocalFileStorage`, a folder (`STORAGE_LOCAL_DIR`), with each file's type in `<file>.type`. `./gradlew :server:run` uses `local-storage/` at the project root, which git ignores. Refused outside dev, because a redeploy would lose the files.

The bucket stays private: images go through the server, to signed-in users only. Tests run the S3 storage against Adobe's S3Mock in a container, and the routes against a temporary folder.

**Photos** (migration `V7__extinguisher_photos.sql`): `extinguisher_photos`, one row per uploaded image, never deleted. A unique index allows one current photo per extinguisher and kind (`equipment`, `location`); replacing or deleting one sets `removed_at` and `removed_by` and keeps its image, so the history stays.

**Routes**:
- `GET /extinguishers/{id}/photos/{kind}`: the image, every profile. It never changes (a replacement has a new ID), so it is sent with `Cache-Control: private, max-age=31536000, immutable` and the photo ID as `ETag`;
- `PUT /extinguishers/{id}/photos/{kind}` with the image as the body, and `DELETE`: administrators and coordinators; both return the extinguisher. The type comes from the image's first bytes, not the request: JPEG, PNG, or WebP (`415 unsupported_file_type`), up to 10 MB (`413 file_too_large`, checked while reading). A storage failure is `503 storage_unavailable`; if saving the row fails after the upload, the image is removed again;
- Extinguisher responses list the current `photos` (kind, ID, type, size, when and by whom).

**Apps** (`app/shared`, `presentation/extinguisher/Photos.kt` and `photos/`), from the Claude Design screens:
- "Fotografias" in the extinguisher details: the two slots side by side (at most 720 dp wide on wide screens), each with its thumbnail, date, and author; "Adicionar foto" for administrators and coordinators, "Sem foto" for everyone else; upload progress; errors with "Tentar novamente" (connection) or "Escolher outra foto" (wrong type or size); a thumbnail that did not load, with "Tentar novamente";
- The viewer: full screen on phones, a large dialog on wide screens, always dark, with "Substituir" and "Eliminar" (which asks first: "Fica guardada no histórico.");
- `ExtinguisherDetailsViewModel` keeps a `PhotoSlot` per kind and the open `PhotoViewer`. Images are downloaded with the signed-in client (`GetPhotoUseCase`) and decoded with Compose's `decodeToImageBitmap`, without an image library; an upload shows the bytes it sent instead of downloading them again;
- `rememberPhotoPicker` (expect/actual): Android uses the system photo picker and the camera app (a FileProvider, `<applicationId>.photos`, in the Android app's manifest); iOS uses `UIImagePickerController` (`NSCameraUsageDescription` in `Info.plist`); the web uses a file input. Android and iOS send a JPEG (quality 85) of at most 2048 pixels with the rotation applied, which also converts HEIC; the web sends the file as it is.
- `UploadPhotoUseCase` checks the type (`ImageType`) and sends a photo over 2 MB (`PhotoCompression.TARGET_BYTES`) through `ImageCompressor` (expect/actual in `photos/`) first. Android decodes the photo already scaled down (`inSampleSize`), applies its EXIF orientation, and re-encodes it as JPEG at the highest quality from 90 to 50 that fits 2 MB, with the longer side at most 2048 px. iOS redraws it upright at most 2048 px, with the same quality steps. The web does the same in the browser (`photos/ImageCompressor.web.kt`): `createImageBitmap` decodes it upright from its EXIF orientation, it is drawn at most 2048 px on its longer side over a white background (so a transparent PNG or WebP does not turn black) on an `OffscreenCanvas`, and `convertToBlob` encodes JPEG with the same quality steps. If the browser cannot (no `OffscreenCanvas`, an unreadable image, nothing fits) the photo is sent as it is. `ImageCompressor.compress` and `fitQuality` are `suspend` for this, because encoding in a browser is asynchronous. A photo still over the server's 10 MB limit (`PhotoRules.MAX_BYTES`) is refused before sending. The upload has an idle timeout of 120 s and no total time limit (`ExtinguishersRepositoryImpl.uploadPhoto`).

**CORS** allows `GET`, `POST`, `PUT`, and `DELETE`. On the web Ktor reports a failed fetch as a `kotlin.Error`, so `sendOrNull` and `bodyOrNull` catch every `Throwable` (except cancellation) and report it as no connection.

### Maintenance visits
MVP-007, REQUIREMENTS sections 6 and 7. Server in `server/.../visits` (domain, data, routes); bodies and enums in `core`, `visits/`. Apps in `app/shared`, `visits/` (domain, data) and `presentation/visit`.

**Tables** (migration `V8__maintenance_visits.sql`): `workshops` (the client's fixed and mobile workshops), `rejection_reasons` (a starting list, to confirm; blocking ones make APV unavailable), `maintenance_visits` (a unique index allows one visit in progress per installation), and `visit_extinguishers`, one row per extinguisher of a visit, with the checks, conditions, operations, and rejections as JSON text.

**Rules** (`VisitRecord`): an extinguisher's status in the visit (planned, verified, APV, REJ, or a quick outcome) comes from what was recorded; the planned operations alone do not make it verified. `blockers()` says what keeps the visit from concluding. A replacement is applied to the registry at once and is final. Submitting needs every extinguisher accounted for and the technician's and the customer's signatures; the registry follows only when the visit is validated (see Visit validation).

**Routes**: `GET /installations/{id}/visit-preparation`, `POST /installations/{id}/visits` (`409 visit_in_progress`), `GET /installations/{id}/visit`, `GET /visits/{id}`, `PUT /visits/{id}/extinguishers/{extinguisherId}`, `POST /visits/{id}/extinguishers` (`409 extinguisher_in_other_installation` with `ExtinguisherElsewhereResponse`), `POST /visits/{id}/extinguishers/{extinguisherId}/move`, `POST /visits/{id}/submit` (`409 visit_incomplete`, `400 missing_signature`, `400 signature_too_long`, `400 invalid_signer`). `SubmitVisitRequest` carries `signatures`, `technicianInChargeId`, and `coordinatorId`. On submit the technician's signature may be left out to use their saved one (`400 missing_signature` if they have none); `technicianInChargeId` and `coordinatorId`, when sent, must each be an active user of that profile with a saved signature (`400 invalid_signer`, also for an ID that is not one); without them that line of the report is blank. The offline package carries the `signers` (as `GET /signers`). The coordinator's on-site `coordinator` signature and `coordinatorName` in `signatures` are still accepted and stored for app versions that collect them. The maintenance technician's and the customer's signatures, and that on-site one, are limited to 200000 characters. `VisitResponse` returns `submittedBy` (who submitted, whose signature the technician's is; it can be someone other than `technician`, who opened the visit), `technicianInChargeId`, `coordinatorId`, and the objects `technicianInCharge` and `coordinator` (`id`, `name`, `signature`), read from the users as they are now, not from the report's snapshot. Every profile reads; administrators, coordinators, technicians in charge, and maintenance technicians carry out visits. Changes return the whole visit.

**Apps**: `VisitStartScreen` (preparation, then opening), `VisitScreen` (the list; on wide screens the selected extinguisher is edited beside it), `VisitRecordScreen` (one extinguisher, a step at a time on phones), `VisitConcludeScreen` (blockers, summary, signatures, submitted). Each save is handed to the screens behind (`VisitViewModel.show`, `VisitConcludeViewModel.show`), so they are up to date when shown again. Signatures are drawn on `SignaturePad` and sent as SVG path data in a 600×200 box. `VisitConcludeScreen` uses the technician's saved signature instead of the pad when they have one (and leaves it out of the request), and offers the signers for "Técnico responsável" and "Técnico coordenador": one is chosen automatically, with several the technician must choose, with none that line stays blank and the screen says so. It opens without waiting on the network (saved signature and signers kept on the device, replaced by the server's answers); with no signers on the device and no answer from the server it offers a retry, and lets the technician conclude with those lines blank, saying that the report will have no technician in charge or coordinator signature. After `invalid_signer` it asks for the signers again. The name shown is the signed-in user's, who signs, not who opened the visit. A saved signature that arrives from the server after the technician drew one, or while the pad is open, does not replace it. Going back to the summary or resuming the app reads the visit again and keeps the signatures, the customer's name and the chosen signers. There is no coordinator pad or typed coordinator name.

### Extinguisher history
MVP-010, REQUIREMENTS section 9. Server: `visits/` (`ExtinguisherHistoryUseCase`, `GET /extinguishers/{id}/history`), reading `visit_extinguishers` joined to `maintenance_visits` with status `validated`, newest first. Apps: `ExtinguisherDetailsViewModel.history` (`ExtinguisherHistoryState`) and the "Histórico" section of `ExtinguisherDetailsScreen`. A visit that is open or submitted does not appear: validating it is what adds it.

### Visit validation
MVP-009, REQUIREMENTS sections 3.2, 5.1, 9, and 13, and decision 27. Same packages as maintenance visits.

**Tables** (migration `V9__visit_validation.sql`): `maintenance_visits` gains the `validated` status with `validated_at` and `validated_by`; `visit_corrections` keeps each change made after submission: the visit, the extinguisher, the reason, who, when, and the record as it was (`previous_record`, JSON).

**Rules**:
- A visit goes `in_progress` → `submitted` → `validated`. Administrators, Coordinator Technicians, and technicians in charge validate (`VALIDATION_ROLES`); the server refuses everyone else with `403`;
- `CorrectVisitRecordUseCase` changes one extinguisher's record in a submitted visit. The reason is required (`400 missing_reason`); the corrected record must be consistent (`400 invalid_visit_record`) and complete, as on site (`409 visit_incomplete`); sending the same record again is not a correction. A replacement changed the registry when it was recorded, so a correction can neither make nor undo one;
- `ValidateVisitUseCase` updates the registry: the installation's `last_maintenance_on`, the charge and hydraulic test dates (as recorded, or the visit's date for those operations), and it removes from service the extinguishers taken to the workshop. Afterwards the visit cannot be corrected or validated again (`409 visit_not_submitted`);
- The reference values of the next visit ("Anterior") and the forecast of new extinguishers come from the last validated visit;
- Visits submitted before this item already updated the registry; they still wait for validation, and validating them changes nothing that is already up to date.

**Routes**: `GET /visits?status=submitted` (the visits awaiting validation, oldest submission first, as `VisitSummaryDto`), `PUT /visits/{id}/extinguishers/{extinguisherId}/correction` (`CorrectVisitRecordRequest`: the record and the reason), `POST /visits/{id}/validate`. `VisitResponse` now carries `validatedAt`, `validatedBy`, the `signatures`, and the `corrections`. `GET /planning/summary` returns `visitsAwaitingValidation` (0 for profiles that do not validate).

**Apps**: the dashboard shows "Manutenções a aguardar validação" to coordinators and administrators (`AppUiState.SignedIn.canValidateVisits`), which opens `VisitValidationScreen` (the list). A visit opens `VisitReviewScreen`: who did it and when, the totals, rejections and anomalies, the extinguishers, the corrections, the signatures (as the report will print them: the maintenance technician who submitted, the chosen technician in charge and coordinator, customer; an older visit shows its on-site coordinator signature as the coordinator's; with no technician in charge that line always reads "Sem assinatura", because the Termo will be blank there), and "Validar manutenção" with a confirmation. An extinguisher opens `VisitRecordScreen`; for a submitted visit and a user who may validate it is in correction mode (`VisitRecordUiState.Content.correcting`): every step at once, "Guardar correção", and a dialog for the reason. The screens were built from the existing components; they are not in the Claude Design canvas yet.

**Not yet**: the planning listing's statuses that depend on visits (in progress, awaiting validation, validated), sending a visit back to the technician, reopening a validated visit, and sending the report by email (see Maintenance reports).

### Maintenance reports
MVP-012, REQUIREMENTS section 8 (template `Relatório Extintores tipo AL24`). Spec: `documentation/specs/2026-12-18-report-pdf-design.md`. Server in `server/.../reports` (domain, data, pdf, routes); `ReportDto` and the report fields of `VisitResponse` in `core`. Apps in `app/shared`, `reports/PdfOpener.*` and `presentation` (`ReportCard`, `ReportOpening`, `InstallationReports`).

**Flow**:
- Validating a visit (`ValidateVisitUseCase`) numbers the report and saves its snapshot in the same transaction as the validation (`IssueReportUseCase`). If numbering or the snapshot cannot be saved, nothing changes: the visit stays submitted and the number is given back;
- The PDF is drawn and stored after that transaction commits (`ReportFiles.store`). A failure there is logged and never undoes the validation;
- Two validations of the same visit at the same moment give one report: the visit is locked, and the second finds it already validated and gets `409 visit_not_submitted`;
- The first open of a report whose file is missing (the upload failed, the bucket lost it) draws it again from the snapshot and stores it. The result is byte-identical to the original, because the renderer reads only the snapshot and the PDF metadata (creation date, document ID) comes from it, never from the clock. A bucket that is down answers `503`, not `500`.

**Tables** (migration `V11__visit_reports.sql`): `report_series` (code, prefix, yearly, official; seeded once from the configuration when the server starts), `report_counters` (last number per series and year; year `0` for a series that does not restart), `visit_reports` (one row per report: visit, version, series, year, number, display number, who and when, the `snapshot` JSONB, the renderer version (`RENDERER_VERSION`, now 2 since the Termo draws the technician in charge's signature; kept for information, reports stored with version 1 still open and are redrawn with the current code), and the file key, size and SHA-256, empty until the PDF is stored). `unique (series, year, number)` and `unique (visit_id, version)`: a number is never reused or skipped. The snapshot freezes every value printed. PostgreSQL stores JSONB normalised (key order and spacing change), so never compare the stored snapshot as text.

**Numbering**: `<prefix> <year>/<4-digit number>`, for example `PROV 2026/0001`. The file name is `RIME_<prefix><year>-<number>_<customer number>_<yyyy-MM-dd>.pdf`. The bucket key is `reports/<visit id>/v<version>/<file name>`, content type `application/pdf`. A visit cannot change after validation, so there is only version 1 today.

**Routes** (every signed-in profile): `GET /visits/{id}/report` (`ReportDto`, or `404`), `GET /visits/{id}/report/pdf` (the PDF, rebuilt if missing; `503` while the bucket is down), `GET /installations/{id}/reports` (`InstallationReportsResponse`, newest first). `VisitResponse` carries the visit's `report`, and the extinguisher's history entries carry the `reportNumber` of their visit.

**Configuration**: `REPORT_SERIES`, `REPORT_SERIES_PREFIX`, `REPORT_SERIES_YEARLY`, `REPORT_SERIES_OFFICIAL` (Environments table). Prod refuses to start without `REPORT_SERIES_OFFICIAL=true`. Until decision 5 gives the official numbering, stg uses the default series `PROV`: every page shows a light diagonal "PROVISÓRIO" and the line "Numeração provisória: documento sem validade legal".
- **Switching to the official numbering needs a new series code**, for example `REPORT_SERIES=RIME` with its prefix and `REPORT_SERIES_OFFICIAL=true`. Never set `PROV` to official: its row is seeded once and its counter continues, so the provisional numbers would carry on as official ones. The server takes `official` for the printed document from the configuration, not from the stored row.

**PDF** (`ReportRenderer`, Apache PDFBox 3.0.8, Apache 2.0), drawn like the client's template: the "Termo de Responsabilidade" on a portrait A4 page (the client's header and footer images, ORIGINAL/CÓPIA and the number in a small box under the header), then the equipment pages on landscape A4: the header image with the "Nome do Cliente" / "Morada Intervenção" box, then "Relatório Nº <number>" and ORIGINAL/CÓPIA, the table grouped under "Identificação" and "Verificou", 11 extinguishers per page, each row followed by its "Localização" and "Observação" line (rows the last page does not fill are drawn empty, numbered on, as the template; the equipment pages carry no report title such as "RELATÓRIO DE MANUTENÇÃO DE EXTINTORES"), the legend, the yellow "Observações" box with the certification image under it, the three signatures over their rules, and "N.º ANEPC", "DATA" and "Pág. n/total" on the last line. The header is repeated on every equipment page. One file: the whole set as ORIGINAL, then the whole set as CÓPIA, each with its own "Pág. n/total". Inter Regular and Bold (OFL, `licenses/Inter-LICENSE.txt`) are embedded from `server/src/main/resources/report/fonts/`; the client's images are `report/header.png` (logo, company name, NIF, offices, phones), `report/footer.png` and `report/certification.jpg` (Bureau Veritas NP 4413 / IPAC), kept in the repository until they are made configurable; the statement of responsibility text is `report/termo.txt`, where `**…**` marks the bold parts. Missing optional values print as blank cells, never as "null". `./gradlew :server:renderSampleReport` draws a sample into `server/build/reports/sample-report.pdf` to look at the layout.

**Apps**: "Relatório <número>" on a validated visit (`VisitReviewScreen`, a `ReportCard`), "Relatórios" on the installation (with "Ver todos") and the report number in the extinguisher's "Histórico", which opens it. `PdfOpener` is one `expect`/`actual` per platform: Android opens it with the system viewer through the file provider, iOS with Quick Look (which can also share and print it), the web in a new tab. The web opener reserves the tab inside the click itself, because popup blockers refuse a tab opened after the download. The report fields come from the network only and are not in the offline database, so a visit read offline shows no report.

**Signers**: "Técnico de Manutenção" is who submitted the visit (`submittedBy`; who opened it only when that is missing), with the signature they submitted. The Termo ("Eu <nome>, contribuinte n.º <NIF>…" and the signature under "O responsável técnico") is the technician in charge's, and the equipment page's "Técnico Coordenador de Manutenção" the coordinator's, both chosen when the visit is submitted (`technicianInChargeId`, `coordinatorId` on `SubmitVisitRequest`, stored on the visit). The snapshot copies their name, NIF and signature path when the visit is validated, as the users are then (even if one was deactivated or removed their signature since; a user who no longer exists leaves the line blank), so later changes never alter a report. Signatures are vector paths drawn like the others; no image file is involved. A visit with no technician in charge chosen prints blank lines on the Termo; one with no coordinator chosen prints the coordinator's on-site signature and typed name, if any (visits concluded before the coordinator was chosen). Snapshots are read with `ReportSnapshotJson` (`ignoreUnknownKeys`): the first stg reports hold `technicalLead` with the configured name and NIF and a `signatureSha256` no longer used, and still draw (without that image).

**Not yet**: sending by email (decision 9), a new version after a correction. What is still open is listed in MVP-012 in `ISSUES_TO_FIX.md`.

### Session ID header and API logs
Every request can be traced to the user, the sign-in session, and the run of the app it came from (REQUIREMENTS section 23.4). Header names are in `core`, `api/ApiHeaders.kt`.

**Two session IDs**, logged as separate fields:

| Field | What it is | Set by | Changes when |
|-------|-----------|--------|--------------|
| `appSessionId` | One run of the app | The app: a random UUID created at start (`AppSession`), kept only in memory, sent on every request in `X-Session-Id` | The app starts again (on the web, the page is loaded again). Not changed by login or logout |
| `sessionId` | The sign-in session (the `sessions` row) | The server: the `sid` claim of the verified access token, or the session a login or refresh just opened or continued | The user logs in again |

- The header is not checked against `sid`. The app sends `X-Session-Id` before login, when no sign-in session exists, so the two cannot be equal. The server already reads `sid` from the signed token, so a header copy would add nothing; `X-Session-Id` is only a label for the logs. Logging both links one run of the app to every sign-in session opened during it (this settles the earlier open question of re-login);
- `X-Session-Id` is logged only when it is a UUID in canonical form, so a client cannot write arbitrary text into the logs. A missing or invalid value never rejects the request.

**Request log** (`logging/RequestLogging.kt`, a Ktor plugin): one line per request, logger `com.ricardofrango.firebook.RequestLog`, with the fields `requestId`, `appSessionId`, `sessionId`, `userId`, `method`, `path`, `status`, and `durationMs`. The message is `<method> <path> <status> <duration> ms`; `5xx` responses are logged as `WARN`, the rest as `INFO`.
- `requestId` is a new UUID per request, also returned in the `X-Request-Id` response header, so a request seen in the app can be found in the logs;
- `sessionId` and `userId` are set for signed-in requests and for a successful login or refresh (`ApplicationCall.logSignedIn`). Failed logins have neither;
- Only the path is logged, never the query string, the body, or headers other than `X-Session-Id`. Tokens and passwords therefore never reach the logs (`RequestLoggingTest` checks this);
- Format: `LOG_FORMAT=JSON` (default, for stg and prod) writes one JSON object per line with logback's `JsonEncoder`; the fields are under `mdc` and `timestamp` is in epoch milliseconds. `LOG_FORMAT=TEXT` writes readable lines and is the default of `./gradlew :server:run`;
- To follow a user's actions: filter by `userId`; one sign-in session, by `sessionId`; one run of the app, by `appSessionId`.
- Retention follows REQUIREMENTS section 17. Where the stg and prod logs are kept is decided with the hosting.

### Push notifications
- Firebase Cloud Messaging (FCM) delivers notifications. Android first; iOS through FCM with APNs, in parallel with Android development;
- After login the app registers its device token against the user and session; the token is removed at logout (proposal);
- The backend sends notifications using the Firebase project of the current environment.

### Firebase Analytics
- Each environment reports to its own Firebase project, so dev and stg data never mixes with prod;
- Event names are defined once in shared code (proposal) and follow the list agreed in REQUIREMENTS section 21, item 17.

## Pending Client Decisions

See REQUIREMENTS Section 21 for items awaiting confirmation (do not hardcode these).

## References & Standards

- **Clean Architecture:** Robert C. Martin principles
- **MVVM:** Pattern for separation of concerns
- **Compose Multiplatform:** JetBrains multiplatform UI framework
- **Kotlin Coroutines:** Async/await patterns
- **NP 4413:** Fire Safety maintenance standard

---

**Last Updated:** 2026-10-07  
**Architecture Pattern:** MVVM + Clean Architecture  
**Platforms:** Android, iOS, Desktop (parallel development)  
**UI Framework:** Compose Multiplatform (100% shared)
