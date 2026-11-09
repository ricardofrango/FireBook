This is a Kotlin Multiplatform project targeting Android, iOS, Web, Server.

* [/app/iosApp](./app/iosApp/iosApp) contains an iOS application. Even if you’re sharing your UI with Compose Multiplatform,
  you need this entry point for your iOS app. This is also where you should add SwiftUI code for your project.

* [/app/shared](./app/shared/src) is for code that will be shared across your Compose Multiplatform applications.
  It contains several subfolders:
  - [commonMain](./app/shared/src/commonMain/kotlin) is for code that’s common for all targets.
  - Other folders are for Kotlin code that will be compiled for only the platform indicated in the folder name.
    For example, if you want to use Apple’s CoreCrypto for the iOS part of your Kotlin app,
    the [iosMain](./app/shared/src/iosMain/kotlin) folder would be the right place for such calls.
    Similarly, if you want to edit the Desktop (JVM) specific part, the [jvmMain](./app/shared/src/jvmMain/kotlin)
    folder is the appropriate location.

* [/core](./core/src) is for the code that will be shared between all targets in the project.
  The most important subfolder is [commonMain](./core/src/commonMain/kotlin). If preferred, you
  can add code to the platform-specific folders here too.

* [/server](./server/src/main/kotlin) is for the Ktor server application.

### Running the apps

Use the run configurations provided by the run widget in your IDE's toolbar. You can also use these commands and options:

- Android app: `./gradlew :app:androidApp:assembleDevDebug` (flavors: `dev`, `stg`, `prod`). The dev app calls the server at this machine's local network address, found at build time, so a phone on the same Wi-Fi can reach it; set `firebook.devHost` in `local.properties` to use another address. On Android 17, allow "Nearby devices" when the dev app asks, or requests to the server hang.
- Server: start the local dev database with `docker compose up -d`, then run `./gradlew :server:run` (runs as dev; set `FIREBOOK_ENV` and the `DATABASE_*` variables to choose another environment). The local database listens on port 5433 and the server on 8082, so they do not clash with other local PostgreSQL servers or servers on 5432 and 8080. To use other ports, set `FIREBOOK_DB_PORT` for `docker compose` with a matching `DATABASE_URL`, and `PORT` for the server. Sign in locally as `admin@firebook.dev` / `firebook-dev-admin`, in the apps or with `POST /auth/login`. Each request is logged on one line (readable text locally; `LOG_FORMAT=JSON` gives the stg and prod format).
- Web app (opens on http://localhost:8081 and calls the local server on 8082):
  - Wasm target (faster, modern browsers): `./gradlew :app:webApp:wasmJsBrowserDevelopmentRun`
  - JS target (slower, supports older browsers): `./gradlew :app:webApp:jsBrowserDevelopmentRun`
  - Another environment: add `-Pfirebook.web.environment=stg -Pfirebook.stg.apiBaseUrl=https://...`
- iOS app: open the [/app/iosApp](./app/iosApp) directory in Xcode and run it from there.

### Running tests

Use the run button in your IDE's editor gutter, or run tests using Gradle tasks:

- Android tests: `./gradlew :app:shared:testAndroidHostTest`
- Server tests: `./gradlew :server:test` (requires Docker; tests run against a real PostgreSQL container)
- Web tests:
  - Wasm target: `./gradlew :app:shared:wasmJsTest`
  - JS target: `./gradlew :app:shared:jsTest`
- iOS tests: `./gradlew :app:shared:iosSimulatorArm64Test`

---

Learn more about [Kotlin Multiplatform](https://www.jetbrains.com/help/kotlin-multiplatform-dev/get-started.html),
[Compose Multiplatform](https://kotlinlang.org/compose-multiplatform/),
[Kotlin/Wasm](https://kotl.in/wasm/)…

We would appreciate your feedback on Compose/Web and Kotlin/Wasm in the public Slack channel [#compose-web](https://slack-chats.kotlinlang.org/c/compose-web).
If you face any issues, please report them on [YouTrack](https://youtrack.jetbrains.com/newIssue?project=CMP).