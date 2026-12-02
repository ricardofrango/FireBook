# Save Password Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** After a successful login, and after the user changes their password, ask the platform password manager to save (or update) the email and password, so the user is asked "save this password?" by the system.

**Architecture:** The two view models never touch the platform. On success they hand the email and password to a shared `PasswordSaveRequests` queue (Koin single). A `PasswordSaveHost()` composable at the root of `App()` reads the queue and calls a platform `PasswordSaver` (`expect`/`actual`). It sits at the root because the login screen and the forced change password screen both disappear as soon as the session changes, which would cancel a save started there. The change password screen gets the email from the signed-in user, which is now stored with the session so it survives a restart.

**Tech Stack:** Kotlin Multiplatform, Compose Multiplatform 1.12.1, Koin, kotlinx.coroutines `Channel`, AndroidX Credential Manager (`androidx.credentials`).

**Spec:** REQUIREMENTS_EN.md section 23.1 (last item); TECHNICAL.md "Authentication and sessions", "Still open", "Save login in the password manager (FOUND-009)"; ISSUES_TO_FIX.md FOUND-009. Plus the request in this session: also update the saved password after a change on the change password screen, passing the user's email to that screen.

## Decisions taken in this plan

- **The question is the platform's own prompt.** On Android, Credential Manager shows the system sheet ("Save password to Google Password Manager?" or "Update password?"). The app draws no dialog of its own, so the user is never asked twice.
- **Platforms:** Android saves for real. iOS and the web get a no-op `PasswordSaver` for now. iOS saving needs the Associated Domains entitlement and `apple-app-site-association` on a web domain that isn't decided yet. The web draws to a canvas, so saving needs the Chromium-only `PasswordCredential`, which kotlin-wrappers 2026.9.3 does not declare (it has only `CredentialsContainer.store`). Both stay open under FOUND-009.
- **Saving only, not filling in.** Filling the login form from a saved password (`GetCredentialRequest`, autofill content types) is the other half of FOUND-009 and is out of scope.
- **Temporary passwords are never saved.** A login whose user has `mustChangePassword = true` offers nothing. The forced change that follows offers the new password, which is that user's first save.
- **The email reaches the change password screen through the session, not the route.** `ChangePasswordRoute` is part of the browser URL on the web (`BindBrowserNavigation`), so it must not carry the email. `ChangePasswordViewModel` reads it from the signed-in user. `StoredUser` gains `email` so a restarted app still has it; this reverses the "no email" note in TECHNICAL.md. The email is stored with the tokens, which are encrypted on Android and iOS.
- **The saved login uses the email the server returned** (`LoginResult.Success.user.email`, already normalised), not the text as typed.

## Global Constraints

- Never save after a failed login or a failed password change.
- Never block or delay sign-in or the password change on the save; a refusal or an error is ignored.
- The password is held only as long as the save request needs it; the app keeps only its tokens. Nothing that holds a password is logged: `toString()` hides it.
- No email or password in a route, URL, or log line.
- Branch `feature/save-password` off `develop`, PR into `develop`. Commits end with `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.
- Shared tests run with `./gradlew :app:shared:testAndroidHostTest --tests '<pattern>' --no-daemon` (several minutes; run in the background).

## Review Focus

1. The login screen is disposed the moment the session starts: the save must still happen. Covered by placing `PasswordSaveHost` at the root of `App()` (Task 5) and checked on a device (Task 5, Step 6).
2. The user taps "Not now" or closes the sheet, or the device has no Google account or Play services: sign-in carries on and nothing is shown. Android actual catches `CreateCredentialException` (Task 5); checked on a device.
3. A session stored before this change has no email: the change password screen offers nothing instead of saving under an empty username. Test in Task 4.
4. Logging in with a temporary password must not save it. Test in Task 3.
5. Two saves in a row (a forced change straight after login): only the latest password is offered. Test in Task 2.

---

### Task 1: Store the email with the session

**Files:**
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/auth/data/TokenStorage.kt` (`StoredUser`, its KDoc)
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/auth/data/SessionStore.kt` (`toStored`, `toAuthUser`, class KDoc)
- Test: `app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/auth/data/SessionStoreTest.kt`

**Interfaces:**
- Produces: `StoredUser(id, name, role, mustChangePassword = false, email = "")`. `email` is the last parameter with default `""`, so sessions stored before this change still decode. `SessionStore.user` after a restart carries the stored email.

- [ ] **Step 1: Write the failing tests** in `SessionStoreTest`:

```kotlin
@Test
fun user_emailIsStored_andRestoredAfterARestart() {
    val storage = InMemoryTokenStorage()
    SessionStore(storage).save(SessionTokens("access", "refresh"), user = testUser)

    assertEquals("ana@example.com", storage.tokens?.user?.email)
    assertEquals("ana@example.com", SessionStore(storage).user.value?.email)
}

@Test
fun user_storedBeforeEmailWasKept_restoresWithEmptyEmail() {
    val storage = InMemoryTokenStorage(SessionTokens("access", "refresh", StoredUser("u1", "Ana", Role.MAINTENANCE_TECHNICIAN.id)))

    assertEquals("", SessionStore(storage).user.value?.email)
}
```

Update the existing assertions that build `StoredUser(user.id, user.name, user.role.id ...)` (lines 60, 69, 71, 95) to add `email = user.email` (or `second.email`).

- [ ] **Step 2: Run, expect FAIL** (`email` unresolved): `--tests '*SessionStoreTest*'`
- [ ] **Step 3: Implement.** Add `val email: String = ""` to `StoredUser`. `toStored()` copies `email`; `toAuthUser()` uses the stored `email` instead of `""`. Update both KDocs: the stored user now includes the email, which the change password screen needs to update the saved password.
- [ ] **Step 4: Run, expect PASS**: `--tests '*SessionStoreTest*'`, then `--tests '*AuthRepositoryImplTest*'` (it builds `StoredUser` too; fix any positional construction the same way).
- [ ] **Step 5: Commit**: `feat: keep the user's email with the stored session`

---

### Task 2: The save request queue

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/credentials/PasswordSaveRequests.kt`
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/di/Koin.kt` (`dataModule`: `single { PasswordSaveRequests() }`)
- Test: `app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/credentials/PasswordSaveRequestsTest.kt`

**Interfaces:**
- Produces:
  - `data class PasswordSaveRequest(val email: String, val password: String)` with `toString() = "PasswordSaveRequest(***)"`.
  - `class PasswordSaveRequests { fun offer(email: String, password: String); val requests: Flow<PasswordSaveRequest> }`. It is backed by `Channel<PasswordSaveRequest>(Channel.CONFLATED)` and `receiveAsFlow()`, so a request is delivered once and only the latest unread one is kept. `offer` trims the email and ignores a blank email or an empty password.

- [ ] **Step 1: Write the failing tests**:

```kotlin
class PasswordSaveRequestsTest {
    private val queue = PasswordSaveRequests()

    @Test
    fun offer_isDeliveredOnce() = runTest {
        queue.offer(" ana@example.com ", "my-new-password")
        assertEquals(PasswordSaveRequest("ana@example.com", "my-new-password"), queue.requests.first())
        assertNull(withTimeoutOrNull(100) { queue.requests.first() })
    }

    @Test
    fun offer_keepsOnlyTheLatestUnread() = runTest {
        queue.offer("ana@example.com", "temporary-password")
        queue.offer("ana@example.com", "my-new-password")
        assertEquals("my-new-password", queue.requests.first().password)
    }

    @Test
    fun offer_ignoresBlankEmailOrEmptyPassword() = runTest {
        queue.offer("  ", "my-new-password")
        queue.offer("ana@example.com", "")
        assertNull(withTimeoutOrNull(100) { queue.requests.first() })
    }

    @Test
    fun request_hidesItsContentInText() {
        assertEquals("PasswordSaveRequest(***)", PasswordSaveRequest("ana@example.com", "secret").toString())
    }
}
```

- [ ] **Step 2: Run, expect FAIL**: `--tests '*PasswordSaveRequestsTest*'`
- [ ] **Step 3: Implement** `PasswordSaveRequests.kt` and register the single in `dataModule`.
- [ ] **Step 4: Run, expect PASS**: `--tests '*PasswordSaveRequestsTest*'`
- [ ] **Step 5: Commit**: `feat: add a queue for password save requests`

---

### Task 3: Login offers to save

**Files:**
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/presentation/login/LoginViewModel.kt`
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/di/Koin.kt` (`viewModel { LoginViewModel(get(), get()) }`)
- Test: `app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/presentation/LoginViewModelTest.kt`

**Interfaces:**
- Consumes: `PasswordSaveRequests.offer(email, password)` (Task 2).
- Produces: `LoginViewModel(loginUseCase: LoginUseCase, passwordSaveRequests: PasswordSaveRequests)`.

- [ ] **Step 1: Write the failing tests.** In `before()`, build `LoginViewModel(LoginUseCase(repository), saveRequests)` with `private val saveRequests = PasswordSaveRequests()`. Add:

```kotlin
@Test
fun login_success_offersToSaveWithTheServersEmail() = runTest(dispatcher) {
    viewModel.login("Ana@Example.com", "my-password-123")
    testScheduler.advanceUntilIdle()
    assertEquals(PasswordSaveRequest("ana@example.com", "my-password-123"), saveRequests.requests.first())
}

@Test
fun login_failure_offersNothing() = runTest(dispatcher) {
    repository.loginResult = LoginResult.InvalidCredentials
    viewModel.login("ana@example.com", "wrong-password")
    testScheduler.advanceUntilIdle()
    assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
}

@Test
fun login_withTemporaryPassword_offersNothing() = runTest(dispatcher) {
    repository.loginResult = LoginResult.Success(testUser.copy(mustChangePassword = true))
    viewModel.login("ana@example.com", "temporary-password")
    testScheduler.advanceUntilIdle()
    assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
}
```

- [ ] **Step 2: Run, expect FAIL**: `--tests '*LoginViewModelTest*'`
- [ ] **Step 3: Implement.** In `login`, on `LoginResult.Success`, call `passwordSaveRequests.offer(result.user.email, password)` unless `result.user.mustChangePassword`, before setting `Idle`. Update the class KDoc: a successful login asks the password manager to save, except with a temporary password. Update the Koin line.
- [ ] **Step 4: Run, expect PASS**: `--tests '*LoginViewModelTest*'`
- [ ] **Step 5: Commit**: `feat: offer to save the password after login`

---

### Task 4: Change password offers to save or update

**Files:**
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/presentation/changepassword/ChangePasswordViewModel.kt`
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/di/Koin.kt` (`viewModel { ChangePasswordViewModel(get(), get(), get(), get(), get()) }`)
- Test: `app/shared/src/commonTest/kotlin/com/ricardofrango/firebook/presentation/ChangePasswordViewModelTest.kt`

**Interfaces:**
- Consumes: `ObserveSignedInUserUseCase` (existing, `StateFlow<AuthUser?>`), `PasswordSaveRequests` (Task 2), the stored email (Task 1).
- Produces: `ChangePasswordViewModel(changePasswordUseCase, logoutUseCase, pendingOfflineChanges, observeSignedInUserUseCase: ObserveSignedInUserUseCase, passwordSaveRequests: PasswordSaveRequests)`. New parameters go last so the existing order is kept.

- [ ] **Step 1: Write the failing tests.** Change the helper to `ChangePasswordViewModel(ChangePasswordUseCase(repository), LogoutUseCase(repository), pending, ObserveSignedInUserUseCase(repository), saveRequests)`. Add:

```kotlin
@Test
fun change_succeeds_offersToSaveTheNewPassword() = runTest(dispatcher) {
    val viewModel = viewModel()
    viewModel.change("temporary-1", "my-new-password", "my-new-password")
    testScheduler.advanceUntilIdle()
    assertEquals(PasswordSaveRequest("ana@example.com", "my-new-password"), saveRequests.requests.first())
}

@Test
fun change_fails_offersNothing() = runTest(dispatcher) {
    repository.changePasswordResult = ChangePasswordResult.WrongCurrentPassword
    viewModel().change("wrong", "my-new-password", "my-new-password")
    testScheduler.advanceUntilIdle()
    assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
}

@Test
fun change_withNoKnownEmail_offersNothing() = runTest(dispatcher) {
    repository.signIn(testUser.copy(email = "", mustChangePassword = true))
    val viewModel = viewModel()
    viewModel.change("temporary-1", "my-new-password", "my-new-password")
    testScheduler.advanceUntilIdle()
    // The change itself still succeeds
    assertEquals(ChangePasswordUiState.Changed, viewModel.uiState.value)
    assertNull(withTimeoutOrNull(100) { saveRequests.requests.first() })
}
```

- [ ] **Step 2: Run, expect FAIL**: `--tests '*ChangePasswordViewModelTest*'`
- [ ] **Step 3: Implement.** On `ChangePasswordResult.Changed`, read the email from `observeSignedInUserUseCase().value?.email` and call `passwordSaveRequests.offer(email, newPassword)`; `offer` already ignores a blank email. Update the class KDoc: the new password is offered to the password manager, which saves it or updates the saved one. Update the Koin line.
- [ ] **Step 4: Run, expect PASS**: `--tests '*ChangePasswordViewModelTest*'`, then `--tests '*OfflineModuleTest*'` (it resolves `ChangePasswordViewModel` through Koin).
- [ ] **Step 5: Commit**: `feat: offer to update the saved password after a change`

---

### Task 5: Platform saver and the app-level host

**Files:**
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/credentials/PasswordSaver.kt`
- Create: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/credentials/PasswordSaveHost.kt`
- Create: `app/shared/src/androidMain/kotlin/com/ricardofrango/firebook/credentials/PasswordSaver.android.kt`
- Create: `app/shared/src/iosMain/kotlin/com/ricardofrango/firebook/credentials/PasswordSaver.ios.kt`
- Create: `app/shared/src/webMain/kotlin/com/ricardofrango/firebook/credentials/PasswordSaver.web.kt`
- Modify: `gradle/libs.versions.toml`, `app/shared/build.gradle.kts` (`androidMain.dependencies`)
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/App.kt` (call `PasswordSaveHost()` beside `OfflineNoticeSlot()`)

**Interfaces:**
- Consumes: `PasswordSaveRequests.requests`, `PasswordSaveRequest` (Task 2).
- Produces:
  - `fun interface PasswordSaver { suspend fun save(request: PasswordSaveRequest) }`
  - `@Composable expect fun rememberPasswordSaver(): PasswordSaver`
  - `@Composable fun PasswordSaveHost()`: `koinInject<PasswordSaveRequests>()`, `rememberPasswordSaver()`, and a `LaunchedEffect(requests, saver)` that collects `requests.requests` and calls `saver.save(it)` for each.

- [ ] **Step 1: Add the dependencies.** In `libs.versions.toml`: version `androidx-credentials = "1.5.0"` (or the newest stable on Google Maven); libraries `androidx-credentials = { module = "androidx.credentials:credentials", version.ref = "androidx-credentials" }` and `androidx-credentials-playServicesAuth = { module = "androidx.credentials:credentials-play-services-auth", version.ref = "androidx-credentials" }`. Add both to `androidMain.dependencies` with a comment: `// Saving the login in the password manager (credentials/PasswordSaver.android.kt)`. Release builds have `isMinifyEnabled = false`, so no R8 rules are needed now. If minify is turned on later, add the Credential Manager keep rule for `androidx.credentials.playservices.**`.
- [ ] **Step 2: Common code.** Write `PasswordSaver.kt` (interface and `expect`) and `PasswordSaveHost.kt` as in Interfaces. KDoc on the host: it lives at the root of `App()` because the login and forced change password screens close as soon as the session changes.
- [ ] **Step 3: Android actual.** `rememberPasswordSaver()` takes `LocalContext.current` (the activity) and returns a saver that calls `CredentialManager.create(context).createCredential(context, CreatePasswordRequest(id = request.email, password = request.password))`. Catch `CreateCredentialException` (this includes the user cancelling) and ignore it. Rethrow `CancellationException`. Never log the request.
- [ ] **Step 4: iOS and web actuals.** Each returns `remember { PasswordSaver { } }`, with a KDoc pointing to FOUND-009: iOS needs Associated Domains and the web domain; the web needs `PasswordCredential` (Chromium only).
- [ ] **Step 5: Compile every target.**
  Run: `./gradlew :app:androidApp:assembleDevDebug :app:shared:compileKotlinJs :app:shared:compileKotlinWasmJs :app:shared:compileKotlinIosSimulatorArm64 --no-daemon`
  Expected: BUILD SUCCESSFUL. If the iOS task can't run on this machine, say so in the report.
- [ ] **Step 6: Check on an Android device or emulator with a Google account** (stg or dev build):
  1. Log in with a normal account: the system sheet offers to save. Tap "Save"; it's in Google Password Manager under that email.
  2. Log out and log in again with a wrong password: no sheet.
  3. Log in with a temporary password: no sheet. Change it on the forced screen: the sheet offers to save the new password.
  4. Account menu → change password: the sheet offers to update the saved password.
  5. Tap "Not now" on any sheet: the app carries on as normal.
  Record the results in the task report. If no device is available, say so; don't mark this step done.
- [ ] **Step 7: Commit**: `feat: save the password with Credential Manager on Android`

---

### Task 6: Documentation

**Files:**
- Modify: `documentation/TECHNICAL.md` (Authentication and sessions: the `StoredUser` bullet now includes the email; "Still open" FOUND-009 bullet: Android save after login and after a password change is done, through `PasswordSaveRequests` and `PasswordSaveHost`; temporary passwords are never saved; fill-in, iOS and the web are still open)
- Modify: `documentation/ISSUES_TO_FIX.md` (FOUND-009 status: "In progress: saving on Android done; fill-in, iOS and the web open")
- Modify: `app/shared/src/commonMain/kotlin/com/ricardofrango/firebook/App.kt:114` (the comment still mentions FOUND-008 create account, removed in PR #26; it now covers only forgot password)

- [ ] **Step 1: Edit the three files** as listed.
- [ ] **Step 2: Run the whole shared test suite**: `./gradlew :app:shared:testAndroidHostTest --no-daemon`. Expected: BUILD SUCCESSFUL.
- [ ] **Step 3: Commit**: `docs: record password saving on Android`
- [ ] **Step 4: Push and open the PR** into `develop`, listing the device checks from Task 5, Step 6.
