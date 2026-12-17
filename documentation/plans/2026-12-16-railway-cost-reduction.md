# Railway cost reduction (stg)

**Goal**: run the stg environment for as little as possible, ideally inside the Hobby plan's included $5 of usage a month, without changing how prod will run.

**Scope**: stg only. Serverless (sleeping when idle) is for stg; prod keeps always-on services. Prod does not exist yet, so every prod setting below is a default to keep, not a change to make.

**Status**: approved and in progress (2026-12-17). Tracked as TECH-005, and step 3 as HIGH-005, in ISSUES_TO_FIX.md. Step 3 is done ([#43](https://github.com/ricardofrango/FireBook/pull/43)) and step 2 is done ([#44](https://github.com/ricardofrango/FireBook/pull/44)). Since 2026-12-17 the stg server runs serverless (step 2.3), with the pool settings from steps 1 and 2. Still open: step 0's figures, the usage limits, and step 4.

## What stg runs today

| Service | What it is | What it costs on Railway |
|---|---|---|
| Server | Ktor fat jar on `eclipse-temurin:21-jre` (`server/Dockerfile`), always on | CPU and RAM by the minute. No JVM memory flags are set, so the heap is sized from the container limit, not from what the app needs |
| Web app | nginx serving the built bundle (`app/webApp/prebuilt/Dockerfile`), always on | CPU and RAM, plus egress for every download of the bundle |
| PostgreSQL | Railway's Postgres service with a volume | CPU and RAM by the minute, volume by GB used |
| Bucket | Railway Storage Bucket (S3) for photos | Storage only |

Railway prices (docs.railway.com, read 2026-12-16):
- RAM $10 per GB-month, CPU $20 per vCPU-month, both billed by the minute;
- service egress $0.05 per GB; volume $0.15 per GB-month (only the space used);
- bucket storage $0.015 per GB-month, rounded up to whole GB-months. Bucket egress and all S3 calls are free, but traffic between a service and a bucket counts as that service's egress (buckets are not on the private network);
- Hobby is $5 a month and includes $5 of usage. Builds are free.

**RAM held all month is the biggest cost.** CPU is small for an idle stg, and egress and storage are cents at stg volumes. So the plan does two things: it cuts RAM, and it lets stg sleep when nobody uses it. These are estimates. Step 0 replaces them with the real figures.

## Step 0: measure first (you, in the Railway dashboard)

Without these figures the plan cannot say how much each step saves. Send me:
1. **Workspace → Usage**, last 30 days: the cost per service (server, web, Postgres, bucket) and per resource (CPU, RAM, egress, volume).
2. Each service's **Metrics** tab: RAM in use when idle (at night) and at its highest.
3. **Project Settings → Environments**: whether PR environments are on. Railway bills them as full copies of the environment they are made from.
4. Which environments and services exist. Earlier in this project the Railway environment used for stg may be named "production". Any service or volume that isn't used should go.
5. Whether Postgres backups are enabled. They are kept as storage.

## Step 1: Railway settings only, no code (stg)

These are all made in the Railway dashboard, scoped to the stg environment. Railway scopes every service change to one environment, so prod is not affected.

1. **Usage limits** (Workspace → Usage → Set Usage Limits):
   - an email alert at about $5;
   - a hard limit at about $15.
   - The hard limit takes **every** service in the workspace offline when reached. That is fine while only stg exists, but it must be raised or removed before prod launches.
2. **PR environments off**, unless you want them.
3. **Server JVM memory**: set the variable `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -XX:TieredStopAtLevel=1`.
   - The JVM reads `JAVA_TOOL_OPTIONS` on its own, so neither the Dockerfile nor the code changes.
   - Serial GC keeps the heap small, and C1-only compilation starts faster. That suits a server that will start often once it sleeps.
4. **Replica limits** (service → Settings → Deploy → Replica Limits), set from the idle and peak figures in step 0:
   - server, about 0.5 to 1 GB RAM and 1 vCPU;
   - web, about 128 MB;
   - Postgres, about 512 MB.
   - Railway warns that limits set too low crash the service, so start generous and lower them after a week. Together with `MaxRAMPercentage`, the limit also fixes the heap size.
5. **Smaller database pool**: `DATABASE_MAX_POOL_SIZE=3`. Each Postgres connection is a process using several MB. Stg has a few users, and 3 connections is plenty.
6. **Web app serverless** (web service → Settings → Deploy → Serverless):
   - nginx only serves files and never sends anything out on its own, so it can sleep as it is. No code change is needed.
   - The first request after a sleep may get a `502` (Railway's docs say so). For the web app that means a reload in the browser. That is acceptable for stg.

## Step 2: make the server able to sleep (code, one PR)

Railway puts a service to sleep after 5 to 10 minutes with **no outbound packets**. Database connections count as outbound traffic, including those over the private network.

The server has no background jobs: it has no timers or loops, and only does work on requests. But the HikariCP pool keeps it awake, because with the defaults (HikariCP 7.1):
- `minimumIdle` equals `maximumPoolSize` (10), so the pool always holds 10 open connections;
- each idle connection is pinged every 2 minutes (`keepaliveTime`);
- each connection is replaced every 30 minutes (`maxLifetime`).

So the server sends traffic to Postgres forever and never sleeps. Changes:

1. **Pool settings from the environment** (`ServerConfig`, `application.conf`, `database/Database.kt`):
   - `DATABASE_MIN_IDLE` sets `minimumIdle`. Default: the pool size, so prod and dev behave as today.
   - `DATABASE_IDLE_TIMEOUT_MS` sets `idleTimeout`. Default 600000. HikariCP's minimum is 10000.
   - On stg set `DATABASE_MIN_IDLE=0` and `DATABASE_IDLE_TIMEOUT_MS=10000`. The pool then closes every connection about 10 to 40 seconds after the last request, keepalives stop (they only run on idle connections), and the server goes quiet.
   - Tests: `ServerConfigTest` reads both values and their defaults. Docs: two rows in the TECHNICAL.md Environments table.
2. **Retry the apps' requests on a cold start**:
   - A request to a sleeping server can get a `502` while it wakes. The JVM starts in about 3.5 s locally, plus the time to reach Postgres.
   - Install Ktor's `HttpRequestRetry` in `network/HttpClientFactory.kt`: retry `502` and `503`, for `GET` only, 3 times with growing delays (1 s, 2 s, 4 s).
   - Connection failures are not retried (changed while implementing): Railway's proxy answers a cold start with a `502`, so the connection itself succeeds. With no network, retrying would make every read wait about 7 s before the app falls back to its offline data.
   - Writes are not retried, to avoid doing a change twice. The offline outbox already retries those on its own.
   - This also helps prod during deploys.
   - Tests: a `MockEngine` test that a `GET` answered `502` then `200` succeeds, and a `POST` answered `502` is not repeated.
3. **Turn on serverless for the stg server**, after this PR and step 3's are deployed.
   - Check that it reaches "Sleeping" after about 10 idle minutes.
   - Check that the Android app, the web app and the Android offline refresh (every 6 hours) wake it and get their answer.
4. Docs, in the same PR:
   - the Hosting section of TECHNICAL.md (stg sleeps, prod does not);
   - TECH-005 in ISSUES_TO_FIX.md: progress and PR link.

Expected effect: the server's RAM and CPU are billed only while someone uses stg. Usage during working hours only is roughly a quarter of the month.

## Step 3: stop background retries of refused changes (code, one PR)

This is a bug in offline sync, and it would also cancel most of step 2's saving.

**Today** (Android, `SyncEngine`, `SyncScheduler.android.kt`):
- **The 15-minute job runs while anything waits.** The scheduler keeps the periodic `offline-visits-sync` job while `pendingCount() > 0`. That counts every row in the outbox, including:
  - rows in conflict;
  - rows the server refused.
- **Each background pass calls the server before checking what it will send.**
  - With the app closed, no user is in memory, so `syncOnce()` first asks the server who is signed in (`GET auth/me`).
  - It does this even when it then sends nothing.
- **Refused changes are sent again forever.** A refusal that is not a conflict (a 4xx such as a duplicate number or a validation error) is marked with `recordOutboxAttempt` and resent on every pass. It is refused the same way each time.
  - A conflict is marked (`markOutboxConflict`) and skipped, but it still keeps the job alive. Its pass still calls `auth/me`.
- **Only the user can resolve either kind**, on the Sincronização screen. The options are "Manter a minha versão", "Ver a versão do servidor", "Descartar" and "Remover este extintor".
- **Result:** one stuck change on one phone wakes stg every 15 minutes, day and night, until someone opens the app and resolves it. Railway needs 5 to 10 quiet minutes to put a service to sleep, so the server would be awake most of the month.

**Change:**
1. **Park refused changes.**
   - New outbox column `refused` (SQLDelight migration `2.sqm`), set by `markFailed` for a 4xx that is not a conflict. The exceptions are `401` (session), `408` and `429`, which stay retryable.
   - The server's message is stored with the row, so the Sincronização screen can still show it after a restart without asking the server again.
   - `5xx` and network failures stay retryable as today, because they are temporary.
2. **Background passes skip parked visits.**
   - Like conflicts, a parked visit's rows are not sent, including the rows after the refused one, which wait on it as today.
   - A pass with nothing to send returns before calling `auth/me`. It rebuilds the reported state (conflicts and refusals) from the outbox alone.
3. **The periodic job follows what can be sent.**
   - New store query `sendableCount()`: rows neither in conflict nor parked. The scheduler keeps the 15-minute job only while it is above zero.
   - Conflicts and refusals stay visible on the Sincronização screen and still block logout, as today.
4. **The user can still retry.**
   - "Enviar agora" and "Tentar novamente" call `syncOnce(retryRefused = true)`, which clears the `refused` mark of the user's visits and sends them again.
   - The user's own actions ("Descartar", "Remover este extintor") work as today, then send the rest.
   - Parked changes are also tried again by themselves when the app opens and after each package refresh (every 6 hours), in case the cause was fixed meanwhile. Both moments reach the server anyway, so the server can still sleep. Added in #43 after review.
5. **Home row (HIGH-004).**
   - A refused or conflicting submit no longer shows "A enviar". It shows a new state, `SUBMIT_REFUSED`, with the text "Por resolver: ver Sincronização".
   - Without this, step 3.2 would leave that row saying it is sending something it never will.
6. **Tests:**
   - `SyncEngine` with a `MockEngine` that counts requests:
     - a `422` parks the row;
     - the next background pass makes no request at all, not even `auth/me`;
     - `retryRefused = true` sends the row again;
     - a `503` is retried on the next pass;
     - a `401` is not parked.
   - Scheduler signal: `sendableCount()` leaves out conflicts and parked rows.
   - `OfflineHomeRepository`: `SUBMIT_REFUSED`.
7. **Docs:**
   - TECHNICAL.md, offline sync section.
   - HIGH-005 in ISSUES_TO_FIX.md: status and PR link.

This applies to prod too: there the bug costs battery, mobile data and needless server load rather than Railway sleep time.

## Step 4: database (try, then decide)

1. **Serverless on the stg Postgres**: an experiment.
   - Railway's Postgres docs don't mention serverless, so this needs a test.
   - Once the server's pool is empty (step 2), Postgres has no clients and nothing to send, so it should be able to sleep. The server's first connection over the private network wakes it.
   - HikariCP waits up to 30 s for a connection (`connectionTimeout`), which should cover the wake-up. A server start also has to wait for Postgres before the Flyway migrations run.
   - Keep it if wake-ups are reliable for a week. If they are not, turn it off and keep only the RAM cap from step 1.
2. **Postgres memory**, if step 0 shows Postgres RAM is a large share:
   - start it with smaller settings, for example `-c shared_buffers=64MB -c max_connections=20` in the service's start command;
   - together with the pool of 3, that is enough for stg.
3. **Volume**: nothing to do. It is billed only for the space used, a few hundred MB at most. Railway cannot shrink a volume, so don't enlarge it.
4. **Not recommended now**: moving stg's database to an outside provider with scale-to-zero (Neon, Supabase). It could cost $0, but it adds a second provider, separate credentials, and latency between Railway and that provider. Reconsider only if step 4.1 fails.

## Step 5: photos and the bucket

- **Storage**: photos are compressed before upload (CRITICAL-002), so stg holds little data and costs cents. There is nothing to do.
- **Traffic**: every photo goes through the server. The server reads it from the bucket and sends the bytes to the app (`ExtinguishersRoutes`, `respondBytes`), and uploads go app → server → bucket. Each photo is therefore billed as server egress ($0.05/GB), possibly twice, and it keeps the server awake while it is sent. Download from the bucket itself would be free.
- **Option, later**: the server answers with a short-lived presigned URL, and the app downloads straight from the bucket. Uploads can use a presigned PUT the same way. Costs of this change:
  - The apps cache photos for a year under the server's URL. A presigned URL changes every time, so the cache would have to be keyed by photo id.
  - The Ktor client may send the `Authorization` header along when it follows a redirect to the bucket, and S3 rejects requests with two kinds of credentials. The app would have to ask for the URL and then fetch it without the header.
  - It also touches the Android offline package.
- **Recommendation**: not for stg, because the volume is too small to matter. Decide before prod, once there are real photo counts.

## Prod, when it is created

- Serverless stays off. Use a fixed pool (`DATABASE_MIN_IDLE` unset) and no request retries beyond the `GET` retry.
- Keep the JVM flags and replica limits, sized from stg's measurements.
- Before prod goes live, raise or remove the workspace hard limit, because it would stop prod too. Or put prod in its own workspace with its own limit.

## Order and who does what

| Step | Who | Code change | Risk |
|---|---|---|---|
| 0. Measure | You (dashboard) | No | None |
| 1. Settings: limits, PR envs, JVM flags, replica limits, pool 3, web serverless | You, with my list | No | Low (limits too low crash a service, so start generous) |
| 2. Pool idle settings and GET retry | Me (PR to `develop`) | Yes | Low: defaults keep today's behaviour |
| 3. Park refused changes, sync job only while something can be sent | Me (PR to `develop`) | Yes | Medium: touches offline sync and an outbox migration |
| 2.3 Server serverless, once 2 and 3 are deployed | You toggle | No | Low |
| 4. Postgres serverless (experiment), Postgres memory | You toggle, I check behaviour | No | Medium: wake-up timing |
| 5. Presigned photo URLs | Later, before prod | Yes | Medium: caching and offline package |

## Open questions

1. What do the step 0 figures show? They decide whether the Postgres memory step is worth doing.
2. Usage limits: what alert amount and hard limit do you want?
3. Is it acceptable that the first stg request after a quiet period takes a few seconds, and that the web app's first load may show an error page that a reload fixes?
