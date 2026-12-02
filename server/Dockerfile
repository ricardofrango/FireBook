# Builds and runs the FireBook Ktor server (:server). Railway builds this image from the repo root, with the
# service's Dockerfile path set to server/Dockerfile. Locally: `docker build -f server/Dockerfile .`
#
# Build context is the REPO ROOT. --configure-on-demand makes Gradle configure only :server and :core, so this
# build needs no Android SDK, Xcode or Node.js. Runtime configuration is environment variables only (see
# server/src/main/resources/application.conf): DATABASE_*, JWT_SECRET, FIREBOOK_ENV, STORAGE_*, and PORT (set by Railway).

FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Gradle wrapper and build files first, so the dependency download is cached until they change.
COPY gradlew ./
COPY gradle ./gradle
COPY settings.gradle.kts build.gradle.kts gradle.properties ./
RUN chmod +x gradlew

# settings.gradle.kts includes every module's directory, so app/ must be present even though it is not built.
COPY core ./core
COPY server ./server
COPY app ./app

RUN ./gradlew :server:buildFatJar --configure-on-demand --no-daemon

# ---- Runtime stage: JRE and the fat jar only ----
FROM eclipse-temurin:21-jre
WORKDIR /app

COPY --from=build /app/server/build/libs/server-all.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
