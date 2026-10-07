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
- **DI:** Koin (multiplatform dependency injection)

**Networking & Storage:**
- **HTTP Client:** Ktor Client
- **Serialization:** Kotlinx Serialization
- **Local Database:** SQLDelight (shared between Android/iOS)
- **Encryption:** Platform-native (Keystore Android, Keychain iOS)

**Platform-Specific:**
- **QR Code:** MLKit (Android), Vision framework (iOS)
- **Camera:** CameraX (Android), AVFoundation (iOS)

### Backend

- **Framework:** Ktor Server or Spring Boot
- **Language:** Kotlin
- **Database:** PostgreSQL
- **Object Storage:** AWS S3, Azure Blob, or similar

### Quality & Build

- **Testing:** 
  - Unit tests (domain layer - business logic)
  - Integration tests (data layer - repositories)
  - UI tests (Compose preview + platform-specific)
- **CI/CD:** GitHub Actions

## Platform Strategy: iOS + Android in Parallel

**NOT a future consideration** - iOS development happens alongside Android:

### Compose Multiplatform Coverage

- **100% of UI code** shared via Compose Multiplatform
- Same composables on Android/iOS/Desktop
- Single source of truth for UI logic

### Platform-Specific Only When Necessary

| Feature | Android | iOS | Approach |
|---------|---------|-----|----------|
| Camera | CameraX | AVFoundation | Expect/Actual interfaces |
| QR Scan | MLKit | Vision Framework | Expect/Actual interfaces |
| Local DB | SQLDelight | SQLDelight | Shared (SQLDelight supports iOS) |
| Encryption | Keystore | Keychain | Native wrappers via Expect/Actual |
| Notifications | Firebase Cloud Messaging | APNs | Wrapper interface + implementations |

### Expect/Actual Pattern for Platform Code

```kotlin
// In shared code
expect class PlatformQRScanner {
    suspend fun scan(): String?
}

// androidMain
actual class PlatformQRScanner {
    actual suspend fun scan(): String? {
        // MLKit implementation
    }
}

// iosMain
actual class PlatformQRScanner {
    actual suspend fun scan(): String? {
        // Vision framework implementation
    }
}
```

### Build & Release Strategy

- **Development:** Xcode for iOS, Android Studio for Android (both build from shared code)
- **CI/CD:** Separate build jobs for each platform, same shared code
- **Release:** Parallel releases to App Store and Play Store
- **Versioning:** Same version across platforms

## Repository Pattern (Network + Database)

### Online-First with Offline Fallback

```kotlin
class MaintenanceRepositoryImpl(
    private val remoteDataSource: MaintenanceRemoteDataSource,
    private val localDataSource: MaintenanceLocalDataSource
) : MaintenanceRepository {
    
    override suspend fun create(command: CreateVisitCommand): MaintenanceVisit {
        return try {
            // Try online first
            val dto = remoteDataSource.create(command)
            val entity = mapper.fromDtoToDomain(dto)
            
            // Cache locally
            localDataSource.save(entity)
            
            entity
        } catch (e: NetworkException) {
            // Offline: save locally with sync pending flag
            val entity = command.toDomain().copy(
                syncPending = true,
                syncId = UUID.randomUUID()
            )
            localDataSource.save(entity)
            entity
        }
    }
    
    override suspend fun list(filters: MaintenanceFilters): List<MaintenanceVisit> {
        return try {
            // Online: fetch from server
            remoteDataSource.list(filters)
                .map { mapper.fromDtoToDomain(it) }
                .also { localDataSource.save(it) }
        } catch (e: NetworkException) {
            // Offline: use cached data
            localDataSource.list(filters)
        }
    }
}
```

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

### Sync Flow with Idempotency

1. **Changes are made locally** with UUID + version
2. **Pending sync flag** set on each entity
3. **Sync operation** sends all pending changes
4. **Server processes** with idempotency keys
5. **Conflict resolution** if version mismatch
6. **Local update** after successful sync
7. **Clear pending flag**

```kotlin
class SyncMaintenanceVisitsUseCase(
    private val repository: MaintenanceRepository,
    private val syncRepository: SyncRepository
) {
    suspend operator fun invoke(): Result<SyncReport> {
        return try {
            val pendingVisits = repository.getPendingSync()
            val results = mutableListOf<SyncResult>()
            
            for (visit in pendingVisits) {
                val result = syncRepository.sync(visit)
                results.add(result)
                
                if (result.success) {
                    repository.clearSyncPending(visit.id)
                }
            }
            
            Result.success(SyncReport(results))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
```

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
1. Run tests on every commit
2. Build for Android, iOS, Desktop
3. Deploy to staging
4. Manual approval for production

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
| `PORT` | HTTP port | `8080` |
| `LOG_LEVEL` | Root log level | `INFO` |
| `DATABASE_URL` | PostgreSQL JDBC URL, e.g. `jdbc:postgresql://host:5432/firebook_stg` | None. Required |
| `DATABASE_USER` | Database user | None. Required |
| `DATABASE_PASSWORD` | Database password (secret) | Empty |
| `DATABASE_MAX_POOL_SIZE` | Maximum pooled connections | `10` |

- `ServerConfig.from()` reads these settings at startup, and the server logs which environment it runs in;
- `./gradlew :server:run` sets `FIREBOOK_ENV=dev` and the local dev database settings unless they are already set;
- Secrets (database password, and later the JWT signing key) come only from environment variables and are never committed.

**Android**
- The `environment` flavor dimension has three flavors: `dev`, `stg`, and `prod`. Example tasks: `assembleDevDebug`, `assembleStgRelease`, `assembleProdRelease`;
- `dev` and `stg` get an application ID suffix (`.dev`, `.stg`) and a name suffix (`FireBook DEV`, `FireBook STG`), so all three can be installed side by side. `prod` uses `com.ricardofrango.firebook`;
- Each flavor sets `BuildConfig.FIREBOOK_ENVIRONMENT` and `BuildConfig.API_BASE_URL`. `MainActivity` turns them into an `AppConfig` and passes it to `App()`;
- The backend address can be overridden with the Gradle property `firebook.<env>.apiBaseUrl`, for example `-Pfirebook.stg.apiBaseUrl=https://...`, or with the environment variable `FIREBOOK_<ENV>_API_BASE_URL` (for example `FIREBOOK_STG_API_BASE_URL`) in CI;
- Dev defaults to `http://10.0.2.2:8080` (the host machine as seen from the emulator). Only the dev flavor allows plain HTTP, and only to `10.0.2.2` and `localhost`.

**iOS**
- `app/iosApp/Configuration/Config.xcconfig` defines `FIREBOOK_ENVIRONMENT`, `FIREBOOK_API_BASE_URL`, and `FIREBOOK_BUNDLE_SUFFIX`. `Info.plist` exposes the first two, and `MainViewController` reads them into `AppConfig`;
- Local Xcode runs default to dev against `http://localhost:8080`, with bundle ID suffix `.dev`;
- Stg and prod builds override the values on the `xcodebuild` command line, for example `FIREBOOK_ENVIRONMENT=stg FIREBOOK_BUNDLE_SUFFIX=.stg FIREBOOK_API_BASE_URL=https://...`. Prod sets `FIREBOOK_BUNDLE_SUFFIX` to empty.

**Shared app code**
- `AppConfig` (`app/shared`, `config` package) holds the environment and the backend address. Outside dev, the address must use HTTPS;
- The stg and prod backend addresses are not decided yet and are empty for now. `AppConfig.isApiConfigured` is false until they are set;
- Non-prod builds show the environment name on screen;
- The web app has no per-environment build yet and always runs as dev.

### SQL database
- PostgreSQL, as already listed under Backend. A real instance runs in every environment;
- H2 is not used, including in tests. Server tests run against a real PostgreSQL started by Testcontainers (`postgres:18-alpine`), so Docker must be running for `./gradlew :server:test`. `TestDatabase` starts one container and creates a new empty database for each test;
- The schema is changed only through versioned Flyway migrations in `server/src/main/resources/db/migration`, named `V<n>__<description>.sql`. Applied migrations are never edited; a change always goes in a new file;
- The server applies pending migrations at startup, before it accepts requests. If a migration fails, the server does not start;
- Connections go through a HikariCP pool (`database/Database.kt`);
- `GET /health` returns `200 OK` when the database answers and `503` when it does not, so each deployment can be checked;
- Each environment has its own database. Data is never shared between dev, stg, and prod;
- Local dev database: `docker compose up -d` starts PostgreSQL with database `firebook_dev`, user `firebook`, password `firebook`. These values are the defaults of `./gradlew :server:run` and are only for local development.

### Authentication and sessions
- Login verifies credentials on the backend and returns a JWT access token and a refresh token (see Security Implementation);
- The JWT is signed by the backend (proposal: HS256 or RS256, to choose) and carries the user ID, the session ID (`sid` claim), roles, and expiry time;
- Access tokens are short-lived (proposal: 1 hour, matching the session timeout). Refresh tokens are long-lived (proposal: 24 hours), stored hashed on the server, and rotated on each use;
- Because JWTs are stateless, each session is also recorded server-side so it can be revoked (logout, password change, admin action) before the token expires;
- Passwords are stored only as salted hashes using bcrypt or Argon2 (proposal);
- Forgot password uses a single-use reset token with an expiry time, stored hashed. The delivery provider (email or SMS) depends on REQUIREMENTS section 21, item 9.

### Session ID header and API logs
- The mobile app generates a UUID session ID when it starts, keeps it in memory, and sends it on every request in the header `X-Session-Id` (name is a proposal);
- The backend generates a request ID per request for correlation;
- Each request is logged as structured JSON with: timestamp, request ID, session ID, user ID (after login), method, endpoint, status code, and duration;
- Once login exists, the session ID in the header must match the `sid` claim of the JWT; a mismatch is rejected (proposal);
- Tokens, passwords, and other sensitive data are never logged;
- Open question: whether a new session ID is generated after re-login, or only when the app starts again.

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
