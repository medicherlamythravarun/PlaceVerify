# PlaceVerify

An Android campus placement platform with student, placement-officer and college-administrator portals, Firebase-backed review, government company registry evidence, campus interview research, resume tailoring and in-app/FCM notifications.

> **Status:** Local implementation and automated tests exist, but production deployment, live FCM delivery and complete Android device workflows remain unverified. An administrative approval, government registry entry, or Gemini grounding citation does not prove that a recruiter, job offer or interview account is authentic. The dated phase notes below record earlier milestones; the final section is the current release assessment.

## Contents

1. [Project overview](#1-project-overview)
2. [Technology stack](#2-technology-stack)
3. [System architecture](#3-system-architecture)
4. [Project structure](#4-project-structure)
5. [Features and functionality](#5-features-and-functionality)
6. [End-to-end workflow](#6-end-to-end-workflow)
7. [Algorithms and core logic](#7-algorithms-and-core-logic)
8. [AI and intelligent components](#8-ai-and-intelligent-components)
9. [Backend implementation and API](#9-backend-implementation-and-api)
10. [Frontend implementation](#10-frontend-implementation)
11. [Database design](#11-database-design)
12. [Performance and optimization](#12-performance-and-optimization)
13. [Security and privacy](#13-security-and-privacy)
14. [Testing and evaluation](#14-testing-and-evaluation)
15. [Setup and installation](#15-setup-and-installation)
16. [Technical challenges and solutions](#16-technical-challenges-and-solutions)
17. [Advantages and limitations](#17-advantages-and-limitations)
18. [Future scope](#18-future-scope)
19. [Project summary](#19-project-summary)

## 1. Project overview

### Abstract and purpose

PlaceVerify brings several college placement activities into one Android application. An officer submits a placement drive for review; a super administrator can approve or reject it with a note; students can browse approved college-scoped opportunities, save them, record applications and report suspicious information. An interview-preparation screen requests a company- and role-specific research kit through Firebase Functions. The worker combines provider-grounded public reports with separately labeled AI-generated practice.

The apparent motive, inferred from screen labels and implementation, is to reduce fragmentation in placement announcements and preparation and to add a review step to information students see. The repository does not establish the original author's rationale, stakeholder requirements, measured impact, or competitive comparison. The project addresses a plausible need for a shared placement workflow; it does not guarantee an announcement's legitimacy or submit applications to employers.

### Objectives and users

- **Students:** discover reviewed opportunities, maintain personal records, flag concerns and prepare for interviews.
- **Placement officers:** submit drive details and view opportunity and report screens for their college.
- **Super administrators:** review pending drives and view administrative screens. Some administrative screens are placeholders.

Example applications include a college placement office's internal pilot, a student preparation demonstration, and an academic study of managed mobile/backend integration. These are potential use cases, not evidence of current institutional adoption. The intended outcome is more accessible information and preparation; no improvement in placement rates or time saved has been measured.

## 2. Technology stack

The following are declarations or observed uses, not proof of installed versions or deployed services. Selection rationale is an engineering interpretation; original decisions cannot be verified.

| Technology | What and where | Suitability and possible alternative |
|---|---|---|
| Kotlin 2.2.10 | Android language in `app/src/main/java` | Native Android interoperability; Java or a cross-platform stack are alternatives. |
| Android Gradle plugin 9.4.1, Gradle wrapper 9.6.0 | Build configuration in `app/build.gradle.kts` and `gradle/` | Standard Android build; configured daemon JVM toolchain is 25, distinct from Java 11 source/target compatibility. |
| Android SDK | Compile/target 37, minimum 24; package `com.example.placeverify` | Defines build and device range; actual installed SDK and device support were not checked. |
| Jetpack Compose BOM 2026.02.01, Material 3, Navigation Compose 2.10.2 | Declarative UI and routes under `ui/` and `navigation/` | Compose state updates UI declaratively; Android Views are an alternative. |
| AndroidX Activity Compose, Core KTX, Lifecycle Runtime KTX, Material icons | Android lifecycle, integration, helpers and UI assets | Standard platform libraries; versions are in `gradle/libs.versions.toml`. |
| Kotlin coroutines Play Services 1.8.1 | Firebase `Task.await()` in repository and UI coroutines | Keeps asynchronous work off a blocking call path; callbacks are an alternative. |
| Firebase Android BoM 33.9.0; Auth, Firestore, Functions, Analytics | Client identity, document access, callables and declared analytics dependency | Managed services and SDK integration; SQL plus a custom backend is an alternative. Analytics events and actual collection were not established. |
| Firebase App Check Debug and Play Integrity | Debug and release providers in respective `FirebaseEnvironment.kt` files | Helps establish app provenance; it supplements, not replaces, access control. |
| Node.js 22, Firebase Functions v2, Firebase Admin SDK | `functions/index.js`: callables, Firestore trigger, scheduled recovery and trusted database access | Managed event-driven backend; a container-hosted service is an alternative. |
| Gemini `generateContent` and Google Search grounding | Remote research and practice in `functions/index.js`; default model `gemini-2.5-flash` | Enables generated content and provider-supplied source metadata; curated human content or another provider are alternatives. |
| JUnit 4, AndroidX test/Espresso/Compose test, Node test runner, Firebase rules unit testing | `app/src/test`, `app/src/androidTest`, `functions/*.test.js`, `functions/tests` | Tests at different layers; available tests do not establish complete coverage. |
| npm, Firebase CLI, Gradle wrapper | Dependency management, local emulators, builds and deployment | Lockfile exists for Node; Firebase CLI also appears as a development dependency. |

No OCR, image preprocessing, computer vision, local model training, or local ML dataset was identified. See [`app/build.gradle.kts`](app/build.gradle.kts), [`gradle/libs.versions.toml`](gradle/libs.versions.toml), and [`functions/package.json`](functions/package.json).

## 3. System architecture

The observed pattern is a **layered mobile client plus managed backend and event-driven worker**. It is not a strictly enforced clean architecture: screens instantiate repositories and the interview screen also accesses Firestore directly. There is no separately hosted REST application, formal controller/service/interface layer, or dependency-injection framework in the inspected implementation.

### High-level system

```mermaid
flowchart LR
  U[Student / officer / administrator] --> A[Android app: Kotlin and Compose]
  A --> Auth[Firebase Authentication]
  A -->|Firestore SDK and security rules| DB[(Cloud Firestore)]
  A -->|Firebase callable + Auth + App Check| F[Cloud Functions v2]
  F -->|Admin SDK| DB
  DB -->|research job created| W[Research worker]
  S[Scheduled recovery] --> DB
  W -->|generateContent| G[Gemini API + Google Search grounding]
  W -->|checkpoints and status| DB
```

### Component architecture

```mermaid
flowchart TB
  Activity[MainActivity / FirebaseEnvironment] --> Nav[PlaceVerifyNavGraph]
  Nav --> UI[Role-specific Compose screens]
  UI --> Repo[PlaceVerifyRepository]
  UI -->|research listeners and progress| SDK[Firebase SDK]
  Repo --> SDK
  SDK --> Rules[Firestore security rules]
  SDK --> Callables[Callable functions]
  Callables --> Admin[Admin Firestore SDK]
  Admin --> Store[(Firestore)]
  Store --> Worker[processResearchJob]
  Worker --> Helpers[research.js / quota.js]
  Worker --> Store
```

| Layer | Responsibility and connection |
|---|---|
| Presentation | `MainActivity`, `NavGraph.kt` and Compose screens render roles, validate forms, manage transient state and invoke data operations. |
| Client data | `PlaceVerifyRepository` wraps Firebase Auth, Firestore and callable calls. `InterviewPreparationScreen` additionally uses listeners and progress transactions directly. |
| Identity and access | Firebase Auth tokens contain `collegeId` and privileged role claims; App Check and Firestore rules add separate checks. |
| Trusted business logic | Functions validate input and claims, review drives transactionally and queue jobs. Admin SDK access bypasses client rules. |
| Data | Firestore stores profiles, opportunities, jobs, results and user progress; security rules and indexes are checked in. |
| Research | A Firestore trigger invokes Gemini server-side, validates provider support metadata, checkpoints results and reports status. Scheduler handles selected failed/stale work. |

### Sequence and data flow

```mermaid
sequenceDiagram
  actor Student
  participant App as Android app
  participant Call as requestPreparationKit
  participant DB as Firestore
  participant Worker as Research worker
  participant AI as Gemini
  Student->>App: Select company and role; request kit
  App->>Call: Callable with Auth and App Check
  Call->>DB: Transaction: authorization, cache, quota, job
  Call-->>App: kitId, jobId, cached
  DB-->>Worker: researchJobs creation event
  Worker->>AI: Search-grounded and practice requests
  AI-->>Worker: Content and support metadata
  Worker->>DB: Checkpoint items and status
  DB-->>App: Snapshot updates
  App-->>Student: Status, questions, experiences and progress
```

```mermaid
flowchart LR
  Officer -->|drive details| Submit -->|pending drive and request| Store[(Firestore)]
  Admin -->|decision and evidence| Review -->|approved opportunity and company| Store
  Student -->|company and role| Request -->|cached kit or new job| Store
  Store --> Worker --> Provider[Gemini and Search] --> Worker
  Worker -->|status and results| Store --> Student
```

### Deployment boundary

`firebase.json` configures local emulators and the Functions source; it does not prove a cloud deployment. Debug emulator use is opt-in, and release uses real Firebase configuration. A proposed cloud topology is Android → Firebase Auth/Firestore/Functions → Gemini, with Cloud Scheduler invoking recovery. Actual deployed rules, IAM, model, jobs and environment are unknown. See [`INTERVIEW_RESEARCH_SETUP.md`](INTERVIEW_RESEARCH_SETUP.md) and reconcile its older statements against the current code.

## 4. Project structure

Generated build output, installed dependencies, caches and IDE metadata are omitted; grouped names represent individual files.

```text
PlaceVerify/
├── README.md
├── app/
│   ├── build.gradle.kts, google-services.json
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml, keepRules/rules.keep
│       │   ├── java/com/example/placeverify/
│       │   │   ├── MainActivity.kt
│       │   │   ├── navigation/NavGraph.kt
│       │   │   ├── data/{AuthorizedRole,InterviewResearch,MockData,Model}.kt
│       │   │   ├── data/repository/PlaceVerifyRepository.kt
│       │   │   └── ui/
│       │   │       ├── auth/{Splash,Login,Register,RoleSelection}Screen.kt
│       │   │       ├── student/{StudentMain,StudentHome,SavedOpportunities,
│       │   │       │   OpportunityDetail,ApplicationTracker,StudentNotifications,
│       │   │       │   ReportSuspicious,InterviewPreparation}Screen.kt
│       │   │       ├── officer/{OfficerMain,OfficerDrives,CreateAnnouncement,
│       │   │       │   OfficerReports,StudentEligibility}Screen.kt
│       │   │       ├── admin/{AdminMain,AdminDashboard,AdminVerification,
│       │   │       │   AdminUserManagement,AdminMisinformation}Screen.kt
│       │   │       ├── profile/UserProfileScreen.kt
│       │   │       └── theme/{Color,Theme,Type}.kt
│       │   └── res/{drawable,mipmap-*,values,xml}/
│       ├── debug/{AndroidManifest.xml,java/.../FirebaseEnvironment.kt}
│       ├── release/java/.../FirebaseEnvironment.kt
│       ├── test/java/.../{AuthorizedRoleTest,ExampleUnitTest}.kt
│       └── androidTest/java/.../ExampleInstrumentedTest.kt
├── functions/
│   ├── index.js, research.js, quota.js
│   ├── research.test.js, quota.test.js
│   ├── package.json, package-lock.json, migration-dry-run.cjs
│   └── tests/{rules,seed-emulator,verification-emulator,live-emulator,
│       live-worker,live-quota-emulator,quota-real-emulator,copy-live-cache}.cjs
├── gradle/{libs.versions.toml,gradle-daemon-jvm.properties,wrapper/}
├── build.gradle.kts, settings.gradle.kts, gradle.properties, gradlew, gradlew.bat
├── firebase.json, firebase.verification-test.json, firestore.rules, firestore.indexes.json
├── google-services.json
├── INTERVIEW_RESEARCH_SETUP.md, FIRESTORE_SECURITY_REVIEW.md
└── screenshots/interview-e2e/
```

| Path | Purpose and connections |
|---|---|
| `MainActivity.kt` | Calls `FirebaseEnvironment.configure()` and hosts the Compose navigation graph. |
| `navigation/NavGraph.kt` | `PlaceVerifyNavGraph` connects splash, authentication, role portals, profile, opportunity details and report routes. |
| `data/AuthorizedRole.kt` | `roleFromClaims` permits only recognized privileged claim values and otherwise selects student navigation. |
| `data/Model.kt`, `InterviewResearch.kt` | Kotlin data classes for profiles, opportunities, applications, reports, verification, notifications and legacy research. |
| `data/MockData.kt` | Defines empty mutable collections; it is not evidence of populated demo data. |
| `data/repository/PlaceVerifyRepository.kt` | Auth and profile cache, callable wrappers, deterministic kit ID and Firestore queries/writes; errors are sometimes converted to empty lists. |
| `ui/auth`, `ui/student`, `ui/officer`, `ui/admin`, `ui/profile` | Role-specific composables and user interactions; see the screen inventory below. |
| `ui/theme`, `res` and manifest | Material colors, typography, resources, launcher activity and backup configuration. |
| `src/debug` / `src/release` | Debug App Check and optional emulator hosts versus release Play Integrity and normal Firebase endpoints. |
| `functions/index.js` | Three callable handlers, `processResearchJob`, `recoverResearchJobs`, validation and provider interaction. |
| `functions/research.js`, `quota.js` | Pure text/grounding/deduplication and retry-time helpers. |
| `functions/tests`, `*.test.js` | Local unit, emulator and integration scripts; some `live-*` scripts need special care and are not proof of live success. |
| `migration-dry-run.cjs` | Read-only inventory requiring explicitly selected project and credentials; it does not migrate or authorize users. |
| `firestore.rules`, `firestore.indexes.json`, `firebase.json` | Candidate rules, declared indexes, Functions source and emulator configuration. |
| Existing setup/security notes | Useful historical guidance; check against current source and actual deployed policy before acting. |

## 5. Features and functionality

“Implemented” below means a source path exists; it is not a claim that it was validated against an actual deployment. Inputs/outputs are representative and permissions or network errors may prevent completion.

| Feature and status | Input → output and internal behavior | Key sources |
|---|---|---|
| Registration/login — implemented, configuration dependent | Email/password and registration fields → Firebase Auth session and Firestore student profile. Registration checks required fields and password length; privileged navigation comes from claims. An account may exist even if profile creation fails, with a retry message. | `ui/auth/RegisterScreen.kt`, `LoginScreen.kt`, `PlaceVerifyRepository.registerUser/loginUser`, `AuthorizedRole.kt` |
| Drive submission — implemented | Officer company, role and optional drive details → pending `placementDrives` and `verificationRequests` created in one batch. Invalid input, role, claim or App Check can fail. | `ui/officer/CreateAnnouncementScreen.kt`, `publishDrive`, `publishPlacementDrive` |
| Human review — implemented | Same-college super administrator decision and evidence/reason → transactional state changes; approval creates company and opportunity projections. | `ui/admin/AdminVerificationScreen.kt`, `reviewDrive`, `reviewPlacementDrive` |
| Browse and filter — implemented | Approved college opportunities → cards, local search and filter chips; details show record information. | `StudentMainScreen.kt`, `StudentHomeScreen.kt`, `OpportunityDetailScreen.kt`, `getOpportunities` |
| Save and track — implemented | User saves a visible opportunity or records an application → personal Firestore records. No employer API submission is established. | `OpportunityDetailScreen.kt`, `SavedOpportunitiesScreen.kt`, `ApplicationTrackerScreen.kt`, repository |
| Suspicious reports — implemented | Title, company and reason → pending report; staff screens list reports. Rules allow staff status updates, but an end-to-end moderation UI is not established. | `ReportSuspiciousScreen.kt`, `OfficerReportsScreen.kt`, `AdminMisinformationScreen.kt`, rules |
| Notifications — partial | Reads existing user-scoped documents; a complete creation, push-delivery and read-state UI flow is not established. | `StudentNotificationsScreen.kt`, `getNotifications`, rules |
| Interview kit — integration in progress | Approved company and role → cached/queued job → questions, experiences, source links and per-user progress. Listeners display active, partial, failed and quota states. | `InterviewPreparationScreen.kt`, `requestPreparationKit`, `processResearchJob` |
| Profile and logout — implemented | Loads profile and permits sign-out; profile route also leads to reporting. | `UserProfileScreen.kt`, repository |
| Admin dashboard — demonstrative | Hard-coded metrics and system labels, including an AI scorer label, are display text, not measured analytics or proof of that service. | `AdminDashboardScreen.kt` |
| User management and eligibility — placeholders | Both screens initialize empty lists; there is no connected user-management operation or eligibility algorithm in these screens. | `AdminUserManagementScreen.kt`, `StudentEligibilityScreen.kt` |
| Officer refresh — backend only | `refresh: true` is accepted only for an officer, but the current UI does not expose it. | `requestPreparationKit`, `InterviewPreparationScreen.kt` |
| Migration — inventory only | A read-only script counts existing documents; it does not assign claims, approve drives or apply a migration. | `functions/migration-dry-run.cjs` |

The published `credibilityScore` and `credibilityScoreCheck` are set to zero by the reviewed backend path; there is no verified credibility-scoring model. Search/filter presentation must not be mistaken for a fraud classifier.

## 6. End-to-end workflow

1. `MainActivity` configures Firebase and starts `PlaceVerifyNavGraph`. Splash checks for a signed-in user; otherwise the user can log in or register as a student. Registration validates nonempty fields and a six-character minimum password, then uses Firebase Auth and writes the profile.
2. The app derives privileged navigation from the ID-token role claim. An administrator must provision a trusted nonempty `collegeId` and appropriate role separately; the institution entered on registration is not trusted membership.
3. An officer fills out the drive form. `publishPlacementDrive` checks Auth, officer role, college, App Check and company/role text. It creates a pending drive and matching review request with a batch.
4. A super administrator reviews the same-college request with supporting evidence or a rejection reason. A transaction prevents review of a non-pending or unavailable drive. Approval writes an approved company/role and an opportunity; rejection records its reason.
5. A student queries verified opportunities scoped to their college, views details, saves or records an application, and may submit a suspicious report. Firestore rules constrain client operations. The application record is local to this system.
6. The interview screen listens for approved companies, lets the student select a role and probes the deterministic kit ID. A request checks access, fresh cache, active job, shared provider cooldown and per-user limit. A transaction returns existing work or creates a job.
7. The creation trigger claims the job, makes provider requests, checks support metadata, generates practice, deduplicates and checkpoints. The app listens to kit and result documents and displays labels, links, progress and errors. Quota, partial or failure states can retain earlier results.

```mermaid
flowchart TD
  Start[Open app] --> Signed{Signed in?}
  Signed -- no --> Login[Register or log in]
  Signed -- yes --> Claims[Read role and college claims]
  Login --> Claims --> Role{Role}
  Role -->|officer| Submit[Submit pending drive]
  Role -->|admin| Review[Review with note]
  Submit --> Review --> Approved{Approved?}
  Approved -- no --> Reject[Record rejection]
  Approved -- yes --> Browse[College-scoped opportunity]
  Role -->|student| Browse --> Select[Select company and role]
  Select --> Cache{Fresh or active kit?}
  Cache -- yes --> Results[Show saved or active results]
  Cache -- no --> Job[Queue research job]
  Job --> AI[Search, generate, validate and deduplicate]
  AI --> Results --> Progress[Bookmark or mark complete]
```

**Illustrative example:** An officer submits “Example Corp” / “Software Engineer.” A same-college admin approves with evidence, and a student requests its kit. The UI might show `QUEUED`, then `PARTIAL` with a few source-associated items and generated practice. These names and outcomes are examples, not observed results; counts and timing depend on the environment and provider.

## 7. Algorithms and core logic

These are implementation descriptions; historical selection decisions were not documented. Complexity estimates concern local computation, exclude database/network cost, and assume ordinary hash/set operations. No learned weights or validated credibility score are implemented in these algorithms.

### 7.1 Normalization and deterministic IDs

In [`functions/research.js`](functions/research.js), `norm(s)` performs Unicode NFKC normalization, lowercases, replaces non-letter/non-number runs with spaces, trims, and collapses whitespace. `id(s)` returns SHA-256 hex. `publishPlacementDrive` hashes `collegeId|norm(companyName)`; `requestPreparationKit` hashes `companyId|norm(role)`. Android's `PlaceVerifyRepository.preparationKitId` mirrors the latter using UTF-8 and `Locale.ROOT`.

```text
normalize(value): NFKC → lowercase → replace non-alphanumerics → trim/collapse spaces
companyId = SHA256(collegeId + "|" + normalize(companyName))
kitId     = SHA256(companyId + "|" + normalize(role))
```

Example: ` What is SQL? ` normalizes to `what is sql`. For L input characters normalization and hashing are O(L) time and space. Stable IDs help reuse kits; normalization can merge distinct names and different Unicode case behavior across runtimes deserves testing. Hash collisions are theoretically possible. Authoritative entity IDs are an alternative.

### 7.2 Similarity and source counting

`uniqueQuestions(items)` skips normalized texts shorter than 10 characters, compares each to previously accepted items and merges an exact match or a word-set Jaccard match at least **0.9** when the incoming question has at least five distinct words:

```text
J(A, B) = |A ∩ B| / |A ∪ B|
for each item:
    key = normalize(item.text)
    skip if key length < 10
    find first accepted item with equal key or eligible Jaccard >= 0.9
    if found: add its reported source URL if present
    else: append item with its initial reported URL
return accepted items with sourceCount = number of distinct URL strings
```

Dry run: `What is SQL?` and `what is sql!` have the same normalized key and merge. If two different supported URL strings are added, `sourceCount` becomes 2; this is not a count of verified independent reports. For N candidates and up to W words each, worst-case comparisons are approximately O(N²W), with O(NW) retained text and sets, ignoring URL-copy costs. The first accepted text/origin remains, so ordering can affect representation. This simple rule is explainable but misses semantic paraphrases and ignores word order; embeddings or manual review are alternatives that require quality evaluation.

### 7.3 Grounding and response parsing

`groundedItems(candidate, companyId, role)` joins provider text, reads lines prefixed `QUESTION:` or `EXPERIENCE:`, and uses UTF-8 byte positions to find provider support spans covering the full item. It accepts only HTTP(S) grounding chunks, selects the first valid source and drops unsupported or short lines. For L lines, S supports and up to C chunk references, worst case is roughly O(L·S·C + text size); storage is proportional to input and accepted output. Example: a support span covering only half a line causes the entire item to be dropped. This is conservative attribution to provider metadata, not independent source verification. The provider's offsets and the code's byte assumptions should be tested for Unicode and line endings.

`parsePractice(raw, companyId, role)` removes optional JSON fences, parses an array, accepts entries with string text of at least 10 characters, truncates fields, and marks them `AI Generated Practice`. Invalid JSON or a non-array produces `[]`. Time and space are linear in response size. Model formatting or output truncation can reduce results. Both functions are in `functions/research.js` and are exercised by `research.test.js`.

### 7.4 Opportunity filters

`StudentHomeScreen` applies case-insensitive substring search to title, company and location, then filters the already loaded list. `Verified Only` requires `isVerified` and a credibility score of at least 90; `Flagged` matches unverified records or a score below 50; `High CTC` checks whether the compensation text contains `28`, `24`, `22` or `20`. This is a simple display rule, not numerical salary analysis or fraud detection. The reviewed approval path sets score to zero, so an approved record produced by it can appear under `Flagged` and fail `Verified Only`. For N records and field length L, filtering is roughly O(NL) time and O(N) result space. A typed, normalized compensation field and a real, validated review status would be clearer alternatives.

### 7.5 Cache, quota and recovery

`requestPreparationKit` in `functions/index.js` uses a Firestore transaction. It verifies that the company is approved, belongs to the caller's college, and contains the exact role; an officer claim is required for `refresh`. It reuses active jobs updated within **30 minutes**, or a `COMPLETED`/`PARTIAL` kit completed within **7 days** unless refresh was requested. Otherwise it checks a shared provider cooldown and allows at most **5 new jobs per user in a rolling hour**. This reduces duplicate work; transactions protect concurrent updates, but the per-user rate limit is not a global spending cap.

`retryAtFromResponse` in `functions/quota.js` reads Google RetryInfo, then `Retry-After`, or uses a **one-hour** fallback; it enforces at least one second and bounds the timestamp. Example: with `now=1000` ms and `20.25s` RetryInfo, the retry time is `21250` ms. Filtering R stored rate timestamps is O(R) locally; Firestore and external requests dominate wall time. An alternative is a centralized quota service with explicit cost controls.

`recoverResearchJobs` runs every five minutes, queries at most 200 active/failed jobs, and transactionally supersedes eligible jobs. Active jobs become stale after **12 minutes**; failed jobs use `min(60, 5 × 2^attempt)` minutes, with up to **3** retries. Quota-exhausted jobs are not automatically retried. Its scan is O(min(J, 200)) per run plus database operations; larger backlogs require capacity and pagination review. Provider calls also retry selected transient failures once with a short randomized delay. There is no verified before/after benchmark.

### 7.6 Research state and result limits

`processResearchJob` claims a queued job transactionally, performs three focused search requests, an optional enrichment request and up to four practice batches, checkpointing usable results. `MAX_RESEARCH_CALLS` defaults to 10 and is bounded to 1–12 per attempt, including retries; practice stops once at least **100** distinct questions are available. At most **150 questions** and **100 experiences** are written for a result. `COMPLETED` requires at least 100 questions and at least one reported question; otherwise nonempty results become `PARTIAL`. These are workflow thresholds, not confidence, quality or accuracy scores. Each worker attempt has its own call budget; recovery can create further attempts.

## 8. AI and intelligent components

The intelligent component is a **remote generative model** called from `generate` in `functions/index.js`; it is not trained or run locally. Default model name is `gemini-2.5-flash`, configurable with `GEMINI_MODEL`; the request sets temperature `0.2`, maximum output `8192` tokens and a 45-second timeout. Three prompts focus on technical/coding, assessments/aptitude, and behavioral/experience reports. Google Search grounding is requested on those searches; a separate optional generation enriches reported questions, and practice prompts request JSON arrays. Prompts instruct the model to treat retrieved content as untrusted, but prompt text alone cannot guarantee resistance to injection.

The application does not independently download and verify the cited page or confirm that a report is authentic. Grounding metadata is an association supplied by the provider. It stores a first valid source per extracted line, and `sourceCount` counts distinct retrieved URL strings, not a company statistic. Generated practice and generated answers are labeled in the UI. Outputs may be inaccurate, unsupported, duplicated, stale or incomplete; provider attribution/display terms require review. The worker records provider call/token counts, not model accuracy or confidence.

There is no repository evidence of an OCR pipeline, image processing, feature extraction model, trained classifier, clustering, local training data, model training, confidence calibration or evaluation dataset. Jaccard matching is a traditional set algorithm; Gemini is an external ML-based generative service. `COMPLETED` and the zero-valued credibility fields are not confidence scores.

## 9. Backend implementation and API

The backend consists of Firebase Functions v2 and Firestore rules. `functions/index.js` combines callable handlers and business logic; there are no separate controllers, service interfaces or repository classes on the server. Functions SDK handlers provide callable protocol and App Check enforcement; `identity()` checks the Firebase token and `value()` validates strings. Firestore Admin SDK performs batch writes and transactions. `HttpsError` communicates expected validation/authorization failures; other backend failures may become internal errors. Worker logging uses `console.warn`/`console.error`; no structured monitoring system is established in the repository. Node promises, Firestore triggers and the scheduler make the long-running research asynchronous.

### Callable endpoints

These are Firebase callable functions in `us-central1`, invoked over HTTP POST with the Firebase callable protocol envelope, not conventional manually defined REST endpoints. All set `enforceAppCheck: true` and require Auth plus a nonempty `collegeId` token claim. Firestore operations through the client SDK are separately controlled by rules. Error names below are Firebase callable codes; the SDK/protocol maps them to transport statuses, and unexpected errors may have other codes.

| Method / callable | Request data | Success response | Additional authorization and explicit errors |
|---|---|---|---|
| POST `publishPlacementDrive` | `companyName`, `role`; optional `eligibility`, `skills`, `package`, `recruitmentDate`, `details`, `location`, `deadline` | `{companyId, driveId, status: "PENDING"}` | `PLACEMENT_OFFICER`; invalid company/role → `invalid-argument`; missing/incorrect claim → `permission-denied`. |
| POST `reviewPlacementDrive` | `driveId`, `decision` (`APPROVED` or `REJECTED`), `evidence` for approval or `rejectionReason` for rejection | `{driveId, status}` | `SUPER_ADMIN`, matching college, pending state; `invalid-argument`, `permission-denied`, `failed-precondition`. |
| POST `requestPreparationKit` | 64-character lowercase hex `companyId`, exact approved `role`, optional boolean `refresh` | `{kitId, jobId, cached}`; `jobId` can be null during cooldown | Company must be approved and same-college; refresh requires officer. `invalid-argument`, `permission-denied`, `resource-exhausted`. |

`processResearchJob` is a Firestore `researchJobs/{jobId}` creation trigger (540-second timeout, 512 MiB); `recoverResearchJobs` is scheduled every five minutes. Neither is a public application endpoint. `generate` sends a server-side POST to the Gemini `generateContent` API using the `GEMINI_API_KEY` managed secret. Error handling converts provider quota to a shared cooldown and user-safe status, preserves previous result references and checkpoints, and records failed states. Partial grounded-request or parsing failures can leave a partial result.

## 10. Frontend implementation

The frontend is one Android application using Compose, Material 3 and Navigation Compose. `MainActivity` installs the source-set-specific Firebase environment and starts `PlaceVerifyNavGraph`. Role portals use bottom tabs and `remember`/`mutableStateOf`; `LaunchedEffect` runs asynchronous loads, and `DisposableEffect` installs/removes Firestore listeners. A central ViewModel, dependency-injection container or web frontend was not identified. Repository instances are created by screens; Firebase calls use coroutines and `await()`.

| Screen file | User-facing responsibility |
|---|---|
| `ui/auth/SplashScreen.kt` | Session check and initial navigation. |
| `ui/auth/LoginScreen.kt`, `RegisterScreen.kt`, `RoleSelectionScreen.kt` | Authentication, student registration, validation, loading and error messages. |
| `ui/student/StudentMainScreen.kt`, `StudentHomeScreen.kt` | Student tabs, approved opportunity list, local search and filters. |
| `ui/student/OpportunityDetailScreen.kt`, `SavedOpportunitiesScreen.kt` | Opportunity details, save/unsave and personal saved list. |
| `ui/student/ApplicationTrackerScreen.kt`, `StudentNotificationsScreen.kt` | Display application records and notification documents. |
| `ui/student/ReportSuspiciousScreen.kt` | Report form, submission and result/error state. |
| `ui/student/InterviewPreparationScreen.kt` | Company/role selection, kit status, question search/filter, source links, experiences, bookmark and completion controls. |
| `ui/officer/OfficerMainScreen.kt`, `OfficerDrivesScreen.kt`, `CreateAnnouncementScreen.kt`, `OfficerReportsScreen.kt`, `StudentEligibilityScreen.kt` | Officer tabs, drives, submission and reports; eligibility screen is an empty-list placeholder. |
| `ui/admin/AdminMainScreen.kt`, `AdminDashboardScreen.kt`, `AdminVerificationScreen.kt`, `AdminUserManagementScreen.kt`, `AdminMisinformationScreen.kt` | Admin tabs, hard-coded dashboard, review, empty user-management placeholder and report listing. |
| `ui/profile/UserProfileScreen.kt` | Profile display, reporting navigation and logout confirmation. |

Forms display validation or Firebase errors and disable some actions while busy. Research shows a progress indicator for active states and displays partial/quota/error messages. Several repository list methods catch exceptions and return empty lists, so a network or permission failure can appear indistinguishable from no data. `ProgressControls` starts an asynchronous transaction without a visible failure callback. Cards, lists and a linear progress indicator provide visual feedback; no verified live charts or real dashboard metrics exist. Compose layouts use scrolling and adaptive sizing, but accessibility and responsive behavior across device sizes were not evaluated.

## 11. Database design

Cloud Firestore stores documents and subcollections. Document IDs act as primary identifiers; references such as `collegeId`, `userId` and `companyId` are logical links, not SQL foreign keys. Rules and application logic enforce selected constraints; Admin SDK bypasses rules. There are no SQL joins or database-enforced foreign-key cascades. Fields below describe principal observed fields, not a rigid exhaustive schema; consult models, writes and [`firestore.rules`](firestore.rules) for details.

| Collection / document key | Principal data and operations |
|---|---|
| `users/{uid}` | Auth UID, name, email, role, institution and created time; owner creates student profile and may update allowed fields. Role field is not trusted for authorization. |
| `users/{uid}/savedPlacements/{opportunityId}` | User-owned save marker with `savedAt`; create only for visible verified opportunity, delete by owner. |
| `placementDrives/{driveId}` | Company ID/name, role, college, submission fields, creator, status and review metadata; server writes. |
| `verificationRequests/{driveId}` | Shared drive ID, college, submitted-by, pending/review status and evidence; server-controlled review writes. |
| `companies/{companyId}` | SHA-256 company key, name, college, approved flag, roles map and updated time; server writes. |
| `opportunities/{driveId}` | Approved projection including title, company, location, compensation, deadline, description and evidence; same-college reads under rules. |
| `applications/{id}` | User, college, opportunity, title, company, date, status and compensation; owner creates initial `Applied` record. |
| `misinformationReports/{id}` | College, reporter, title, company, reason, status and date; owner creates and authorized staff may update allowed status. |
| `notifications/{id}` | User/college, display fields and `isRead`; owner read and limited read-state update permitted by rules. |
| `interviewResearch/{opportunityId}` | Legacy research document read path; actual data and writer unverified. |
| `preparationKits/{kitId}` | College, company, role, current/result job IDs, status, counts, timestamps and errors. |
| `preparationKits/{kitId}/interviewQuestions/{id}` | Job-scoped text, origin, generated fields, source information and research timestamp. |
| `preparationKits/{kitId}/interviewExperiences/{id}` | Job-scoped experience summary, source and timestamp. |
| `researchJobs/{jobId}` | Job status, company, role, college, requester, attempt, usage and timestamps. |
| `studentPreparationProgress/{uid}/questions/{id}` | Owner's `bookmarked`, `completed`, `updatedAt`; user-owned client transaction. |
| `researchRateLimits/{uid}`, `researchProviderState/gemini` | Server-only rolling request timestamps and provider cooldown. |

```mermaid
erDiagram
  USERS ||--o{ SAVED_PLACEMENTS : owns
  USERS ||--o{ APPLICATIONS : records
  USERS ||--o{ REPORTS : submits
  USERS ||--o{ PROGRESS : owns
  COMPANIES ||--o{ PLACEMENT_DRIVES : identifies
  PLACEMENT_DRIVES ||--|| VERIFICATION_REQUESTS : reviewed_as
  PLACEMENT_DRIVES ||--o| OPPORTUNITIES : creates_if_approved
  OPPORTUNITIES ||--o{ APPLICATIONS : referenced_by
  COMPANIES ||--o{ PREPARATION_KITS : has
  PREPARATION_KITS ||--o{ RESEARCH_JOBS : runs
  PREPARATION_KITS ||--o{ QUESTIONS : contains
  PREPARATION_KITS ||--o{ EXPERIENCES : contains
```

The diagram expresses intended logical relationships, not enforced relational constraints. [`firestore.indexes.json`](firestore.indexes.json) declares composite indexes for companies `(collegeId, approved)`, opportunities `(collegeId, isVerified)`, applications and notifications `(collegeId, userId)`. Query behavior may require further indexes. The supplied migration script inventories legacy data only; no apply migration or schema version system was found. CRUD behavior varies by path: rules explicitly deny client writes to company, drive, opportunity and job data, and deny application update/delete; server code performs privileged writes.

## 12. Performance and optimization

Implemented measures include the seven-day cache, reuse of an active job, bounded per-attempt provider calls, limited result counts, incremental checkpoints, Firestore listeners, coroutine-based client calls and query indexes. The repository also keeps a process-local profile cache. The research worker is asynchronous relative to the UI, but the three search calls and practice batches execute sequentially; selected Firestore transaction reads use `Promise.all`. Provider calls have a 45-second timeout, and the trigger is configured for 540 seconds and 512 MiB.

Likely costs include external request latency, repeated checkpoint writes, client listeners, quadratic deduplication, and repeated tab-triggered list reads. The recovery scan is capped at 200 jobs per invocation, which could delay large backlogs. These are code-based risk assessments, not measured bottlenecks. There are no verified latency, memory, throughput, cost, scalability or before/after benchmarks. Further optimization should start with instrumentation and load tests; possible work includes paginated recovery, carefully bounded parallelism, more selective reads, reduced checkpoint writes and verified indexes. Provider rate limits, cost and transaction limits constrain parallelism.

## 13. Security and privacy

### Existing controls

- Firebase Auth supplies identity; `roleFromClaims`, callable `identity()` and Firestore rules use token claims instead of trusting a writable profile role. Registration itself does not provision authoritative college membership.
- The three callable functions enforce App Check. Debug uses the debug provider; release uses Play Integrity. App Check does not replace authentication, authorization or careful rules.
- Rules scope many records by college or owner, restrict allowed profile/report/progress fields and deny client writes to server-controlled collections. Server callables validate role, college, record state and some field lengths. Admin SDK bypasses rules and therefore depends on those server checks.
- `GEMINI_API_KEY` is accessed as a Functions secret and is not passed to Android. `GEMINI_MODEL` and `MAX_RESEARCH_CALLS` are non-secret configuration. Avoid committing credentials or sharing debug tokens.
- Firestore is not queried with SQL strings; conventional SQL injection is not the operative query mechanism. Input validation, authorization, untrusted model content and query constraints still matter. No file-upload workflow was identified.

### Risks and verification gaps

The deployed rules, existing custom claims, IAM, App Check registration, cloud logs and production privacy practices are unknown. Self-entered institution is not trusted membership. Firebase Admin access bypasses rules, and provider output may contain malicious instructions or misleading claims despite prompt safeguards. The code accepts only HTTP(S) source links but does not independently validate content or provider attribution obligations. Per-user and per-attempt limits do not impose a global monetary cap. Some repository list functions suppress errors, which complicates operational detection. `android:allowBackup` is enabled; review actual backup rules and retention/privacy needs. User records and reports can contain personal data, so assess least privilege, consent, retention, deletion and logging before real use.

The checked-in rules are a candidate policy, not proof of the deployed policy. Deploying Firestore rules replaces the entire deployed ruleset. Existing setup notes state that all legacy paths are denied, but current `firestore.rules` includes several legacy matches; the notes also contain an older statement that debug always uses Play Integrity, whereas current debug code installs the debug provider. Reconcile the actual deployed rules and configuration, perform cross-college and legacy regression tests, and review provider terms before deployment. See [`FIRESTORE_SECURITY_REVIEW.md`](FIRESTORE_SECURITY_REVIEW.md) and [`INTERVIEW_RESEARCH_SETUP.md`](INTERVIEW_RESEARCH_SETUP.md), treating source code as the current local reference.

## 14. Testing and evaluation

| Test area | Evidence and scope |
|---|---|
| Research and quota unit tests | In the previous analysis of this same workspace, `node --test research.test.js quota.test.js` passed **7 tests, 0 failures**. Tests cover normalization/deduplication, support spans, invalid URLs, source counts, malformed practice and cooldown parsing. This is a narrow local result, not a live provider test. |
| Android unit tests | `AuthorizedRoleTest.kt` tests recognized and unrecognized role claims; `ExampleUnitTest.kt` is an example. Not run in this review. |
| Android instrumented tests | `ExampleInstrumentedTest.kt` exists; AndroidX, Espresso and Compose test libraries are declared. No device test result is claimed. |
| Firestore security | `functions/tests/rules.cjs` covers owner, college, profile and staff scenarios using the emulator. It was not run in this review and cannot validate unknown deployed rules. |
| Integration utilities | `verification-emulator.cjs` and other emulator/live scripts exist for workflow, quota and worker scenarios. Their presence and screenshots do not prove current success. Some can call external services or change emulator data; inspect before running. |

Coverage percentage, production security, model accuracy, source faithfulness, real-device behavior and performance metrics are unverified. Suggested tests include cross-college and forged-claim access, rules merged with the actual legacy policy, concurrent job requests, retry exhaustion, stale worker races, provider quota, malformed/Unicode support spans, inaccurate sources, account/profile partial failure, network loss, process recreation and accessibility. Evaluate AI quality against a reviewed dataset and report precision/recall or other appropriate metrics only after measurement.

## 15. Setup and installation

### Prerequisites

- Windows with PowerShell, Android Studio and Android SDK matching compile SDK 37; emulator or Android device running API 24 or later.
- A compatible JDK. The Gradle daemon toolchain file requests JVM 25, while Java source/target compatibility is 11; Firebase emulator notes request JDK 21 or later. Toolchain and Android SDK availability were not verified here.
- Node.js 22 and npm for Functions; network access for dependency and emulator downloads.
- An isolated Firebase development project configured for Android, email/password Auth, Firestore, Functions, custom claims and App Check. Cloud Functions/Gemini use may require billing, enabled APIs, permissions and provider terms review. Firebase client configuration files are present, but their referenced project's access and suitability are not verified.

### Install and run locally

From the repository root in PowerShell:

```powershell
# Install Node dependencies; this writes local node_modules.
Set-Location .\functions
npm ci
Set-Location ..

# Run only the isolated, pure Node unit tests.
Set-Location .\functions
node --test research.test.js quota.test.js
Set-Location ..

# Build a debug APK configured to use Firebase emulators.
.\gradlew.bat :app:assembleDebug -PuseFirebaseEmulators=true
```

Open the project in Android Studio, install required SDK components, start an Android emulator and install/run the debug configuration with the same Gradle property. The property defaults to `false`; without it a debug build uses configured Firebase services rather than emulators. The debug source uses `10.0.2.2` to reach host ports **9099** (Auth), **8080** (Firestore) and **5001** (Functions); this address is specific to the Android emulator.

In a separate PowerShell window from the root, after installing dependencies:

```powershell
node .\functions\node_modules\firebase-tools\lib\bin\firebase.js emulators:start --only auth,firestore,functions --project <development-project-id> --config firebase.json
```

Replace the placeholder with the explicitly selected development project. The debug App Check provider may still require registration of a private debug token for callable enforcement; never commit or share that token. A seed script exists at `functions/tests/seed-emulator.cjs` and refuses to run unless both expected local emulator host variables are set. Inspect its project selection and effects before running. Emulator data and claims must be provisioned before testing the relevant role paths. The emulator setup does not deploy cloud resources.

For Android unit tests, a normal project command is `./gradlew.bat :app:testDebugUnitTest`; instrumented tests require an available device/emulator and can use `./gradlew.bat :app:connectedDebugAndroidTest`. For the rules suite, after installing dependencies and selecting a suitable JDK:

```powershell
Set-Location .\functions
node node_modules\firebase-tools\lib\bin\firebase.js emulators:exec --only firestore --project demo-placeverify --config ..\firebase.json "node --test tests/rules.cjs"
Set-Location ..
```

These build and emulator commands were not executed as part of the final README update. Emulator JAR downloads require network access. Check the project ID, JDK, Android SDK, emulator ports, college/role claims and App Check registration when diagnosing failures. Empty lists may also conceal permission or connectivity errors because some repository methods catch exceptions.

### Cloud configuration and deployment

Provision claims only in a trusted administrative environment, preserving existing claims and refreshing the user's token afterward. Enable necessary Firebase services, configure Play Integrity/App Check and set the Functions secret interactively with `firebase functions:secrets:set GEMINI_API_KEY` for the selected authorized project. Never paste a real secret into documentation or client code. Configure `GEMINI_MODEL` and `MAX_RESEARCH_CALLS` only as appropriate for the environment. Set provider quotas and billing alerts independently of the per-attempt limit.

Before deployment, export the actual deployed Firestore rules, reconcile them with the candidate rules, and test both legacy and new workflows. Firebase deployment replaces rules and changes cloud resources. For an authorized and reviewed development or production project, the repository's intended command is:

```powershell
firebase deploy --only firestore:rules,firestore:indexes,functions
```

Enable and authorize scheduled recovery and verify model grounding, attribution, source terms, tenant isolation and rollback procedures. The repository does not establish that these steps have been completed; do not interpret the command as evidence of an existing deployment.

## 16. Technical challenges and solutions

The actual development history and challenges encountered by the author are not documented, so the following are problems visible in the current design rather than claims about past events.

| Design concern | Current mechanism | Remaining work |
|---|---|---|
| Trusting user-selected roles and institutions | Token custom claims and server checks for privileged actions. | Provision claims from an authoritative process and audit existing users and deployed rules. |
| Concurrent submissions and duplicate research | Batched drive creation; transactions for review, cache checks and job claiming. | Exercise concurrency, retries and tenant isolation in a controlled environment. |
| Unsupported or fabricated citations | Require provider support spans and HTTP(S) URLs; separate practice from reported content. | Independently validate source fidelity, attribution and authenticity. |
| Quota errors and interrupted work | Shared cooldown, checkpoints, preserved prior result IDs and bounded recovery. | Add global cost controls, alerts, backlog handling and live validation. |
| Existing data and policy | Candidate rules, indexes and read-only inventory script. | Review and merge deployed rules; plan approved migration and rollback. |

No unverified historical development decision or quantitative performance improvement is claimed.

## 17. Advantages and limitations

**Advantages:** native Android interface; managed authentication and document storage; claim-scoped review; atomic related writes; asynchronous, cached research; partial-result preservation; and visible differentiation of reported and generated material. Possible business benefits include a central placement workflow and reduced manual searching, but these have not been measured.

**Limitations and known issues:**

- The admin dashboard's numbers and system labels are hard-coded; user management and eligibility use empty lists. These do not implement live analytics, a credibility engine or eligibility matching.
- The home-screen filter thresholds can flag an approved drive created with the backend's zero credibility score; the CTC filter checks text fragments rather than parsing compensation.
- Registration does not establish a trusted college claim, and a historic profile role is not sufficient authorization. The deployed rules and claim administration are unknown.
- The checked-in rules intentionally deny some direct repository writes such as `addOpportunity` and `updateVerificationRequestStatus`; current publication/review should use the trusted callables. Some list failures become empty lists, hiding the reason for failure.
- Interview content and citations are not independently verified. Results may be partial, and provider terms, grounding display, user privacy and retention need review. Quota handling is not a global budget.
- Notification delivery, officer refresh UI, automated legacy migration and authoritative user management are incomplete or not established. Screenshots are not evidence of current end-to-end operation.
- Production readiness, security, accuracy, test coverage, scalability and live deployment are unverified. No actual measured uptime, fraud detection rate or model accuracy should be inferred from hard-coded UI text.

## 18. Future scope

The following are **proposals**, not existing features:

1. Create audited membership/role provisioning, account recovery and institutional administration backed by authoritative records.
2. Replace placeholders with permission-checked live analytics, eligibility workflows and complete notification delivery; design clear error and offline states.
3. Improve source provenance and attribution, add human review and build a curated evaluation dataset for source faithfulness and generated-answer quality.
4. Evaluate semantic deduplication and retrieval alternatives against labeled examples before replacing the explainable Jaccard rule.
5. Add global spend caps, rate and abuse controls, structured observability, paginated recovery, load testing and documented service-level objectives.
6. Review and merge real deployed rules, add tenant-isolation tests, data-retention/deletion controls, accessibility testing, migration/rollback and staged cloud deployment.
7. Consider institution-specific enterprise features and commercial use only after validating user needs, privacy obligations and provider licensing/terms.

## 19. Project summary

### 30-second introduction

PlaceVerify is an Android placement prototype for students, officers and administrators. Officers submit opportunities for review; students can browse college-scoped approved records and manage personal tracking. An asynchronous Firebase worker builds interview kits using source-associated research and separately labeled generated practice. The project still needs deployment, security and content validation.

### Technical interview explanation

The app uses Kotlin and Compose, with Firebase Auth for identity and token claims for college and privileged roles. An officer's callable creates a pending drive and review request. A same-college super administrator makes a transactional decision; approval creates a company and student-visible opportunity. Students use Firestore-backed saved records, application tracking and reports. For interview preparation, the app selects an approved company and role, computes a deterministic kit ID and requests a cached or new job. A Firestore trigger calls Gemini with Search grounding, validates provider-reported support spans, generates labeled practice, deduplicates and checkpoints results. The client observes results and stores progress. The design includes rate limits, cooldown and recovery, but none proves the truth of a source or replaces production security testing.

### Resume-ready description

Developed an Android placement workflow prototype using Kotlin, Jetpack Compose and Firebase, combining claim-scoped drive review with asynchronous, cached interview research. Adapt this statement to your own verified contribution; repository contents do not establish individual authorship.

### Conclusion

PlaceVerify demonstrates a cohesive mobile and managed-backend workflow. Its next step is to validate the security policy, source provenance and real deployment before relying on it for institutional decisions.


### Phase 1 stabilization in progress

Administrative approval does not establish legal company verification or recruitment safety. New approved projections retain the legacy `isVerified` visibility flag while recording approval, legal verification and risk separately. Legacy records without the new fields show verification as unavailable. The verified filter requires an explicit legal verification status, and the compensation filter uses structured annual INR data when present; it does not infer values from free text. The review workflow does not currently establish legal verification or populate structured compensation. Portal access refreshes token claims and requires college membership. Other screens still suppress some repository errors; full authentication and workflow validation remain necessary before Phase 1 completion.


### Phase 1.1 local stabilization

The student, officer and administrator list screens load independently through lifecycle-aware StateFlow states, with retryable errors; relevant Firestore reads require the server so offline cache is not mistaken for an empty server result. The officer drive list shows pending, approved and rejected review states. A candidate composite index for the college-scoped pending queue is included locally and must be reviewed before deployment. The existing interview listeners are disposed with their composables; progress errors are visible.

Membership and privileged-user provisioning, legal CIN/LLPIN verification, structured compensation entry, user management and student eligibility remain future-phase work. Android device testing of authentication, lifecycle and network interruption is still required. Emulator results do not validate deployed rules, indexes, production configuration or real-device behavior.


### Phase 2 local implementation in progress

The company-registry screen searches a separate Firestore cache through App Check-enforced callables. A super administrator with the separately provisioned `registryAdmin: true` claim can manually record evidence from an HTTPS `mca.gov.in` or `data.gov.in` URL, with the source date, legal name and registry status. Imports and lookups are recorded; lookups are rate limited. The data is administrator-recorded evidence, not a live official API response. Search history is private to the requesting college member. A missing record is not evidence of fraud, and incorporation is not proof of recruitment authenticity.

[MCA master-data help](https://www.mca.gov.in/MCA21/dca/WebHelp/Help_MCA21_English.pdf) describes company and LLP master-data searches; [data.gov.in company master data](https://data.gov.in/catalog/company-master-data) lists a downloadable MCA dataset and catalog API. The platform states that content is subject to the [Government Open Data License - India](https://data.gov.in/). Confirm dataset field coverage, actual snapshot date, API registration, current terms and permitted use before importing; catalog update dates do not guarantee individual-record freshness. The callable also supports on-demand exact CIN and legal-name lookups through the government API; it does not bulk-import the dataset. The test fixture is synthetic and is not a real registry record.

Student academic details are self-reported and do not establish membership. New structured drives can accept college registrations with server-side eligibility checks and UTC end-of-day deadlines. Registration is not an application to an employer. Staff outcomes produce database notifications; push messaging is not configured. Legacy drives without structured criteria or valid deadlines cannot accept these registrations. Existing data is retained.

Phase 2 remains incomplete; later sections describe subsequent local implementation and outstanding workflows. Candidate functions, rules and indexes are local only; do not deploy before security review and authorization.


### Phase 2 continuation: local membership and drive changes

Authenticated users may request student or officer membership in an active college; a same-college super administrator reviews the request. Approval sets trusted Firebase Auth claims server-side and records college membership on the profile. Auth and Firestore cannot be changed atomically: if approval remains `PROCESSING`, a same-college administrator can retry it. Trusted setup must create `colleges/{collegeId}` with `name` and `active: true`, and bootstrap at least one same-college super administrator with custom claims outside the app. No in-app process grants super-admin or registry-admin claims.

Officers can save drafts, submit drafts or rejected drives, cancel unapproved drives, and close approved drives they created; closure hides the opportunity and blocks further registrations. New submissions also accept a CIN/LLPIN, HTTPS company and external application links, hiring rounds, skills, structured compensation and eligibility criteria. These supplied details are not independently authenticated. Student eligibility can be checked before registering and eligible non-final registrations can be withdrawn. Academic eligibility remains self-reported. Complete account management and additional workflow requirements are not yet complete; later sections describe subsequent draft editing and registry integration.


### Government registry integration and local verification

`searchCompanyRegistry` uses the `DATA_GOV_API_KEY` Firebase Functions secret server-side for exact CIN and exact legal-name searches of the data.gov.in MCA resource. LLPIN searches use the manual evidence cache; this company dataset is not assumed to cover LLPs. It validates identifiers and returned names, normalizes government fields, records the resource update date separately from retrieval time, and stores government records separately from college-specific recruiting companies. Manual evidence remains separately labeled. Records do not authenticate a recruiter or offer.

On-demand cache entries use a configurable `REGISTRY_CACHE_HOURS` (1?168; default 24), a one-hour negative cache, a per-query lease, and a shared request budget. Forced re-verification bypasses the freshness check; service failures preserve existing records and return stale status when possible. Search is exact rather than partial. An officer can search and select a record; a drive receives a canonical link only when the cached government CIN and legal name match. Displayed submission-time evidence can become stale and should be rechecked.

For local emulators, configure `DATA_GOV_API_KEY` in the ignored Functions secret file using the Firebase emulator secret mechanism. For a separately authorized cloud deployment, configure the Functions secret using Firebase secret management and review IAM, rules, indexes, App Check, API quotas and source terms; never put credentials in Android code or logs. Live local tests used only bounded lookups, including the supplied known CIN and legal name and a synthetic nonexistent CIN. The isolated emulator smoke also checked cache creation, reuse and stale refresh. Device validation so far is limited to launching the app on a read-only headless Android emulator; it does not establish end-to-end portal operation.

Membership approvals use an idempotent `PROCESSING` state and can be retried by a same-college administrator; audit events record attempts. Auth and Firestore updates are not atomic and still require operational monitoring. FCM delivery and comprehensive device workflows remain incomplete; later sections describe account suspension and draft editing.


Local validation for this update: Android debug build and unit tests passed; 12 Node unit tests passed; the Firestore rules emulator suite and the Auth/Firestore/Functions integration suite passed. The combined integration suite uses mocked or synthetic records except for the separately invoked bounded government smoke test. That smoke test passed live CIN/name and missing-CIN checks, cache creation/reuse, stale refresh and source metadata checks. A headless read-only Android emulator launched the app; no complete three-portal workflow or live FCM delivery was tested.


### Phase 2 further local work

Officers can save incomplete drafts, edit their own drafts and rejected submissions, and submit them for review. Submission validates structured fields and links matching government evidence if available. Administrators can request suspension or activation of same-college non-super-admin accounts with a reason. Suspension is enforced against existing tokens through Firestore account controls as well as Firebase Auth disabling and refresh-token revocation. Auth and Firestore updates are not atomic; administrators must retry operations left processing. Existing accounts without a control record remain active for compatibility, so accounts disabled externally need reconciliation. All super-admin accounts are protected from these actions.

New drives may specify a registration limit; a transaction maintains the active registration count, and withdrawal frees a place. Legacy drives remain usable without a limit. Government record refreshes save history, and supported drive submissions retain their evidence snapshot; the detail screen shows a summary and supports re-verification. This is still not proof of recruitment safety.

FCM push delivery, a complete audit/history interface, account search and full device-level workflows remain incomplete. These changes have not been deployed. Review rules, indexes, error recovery, migrated records and operational setup before any authorized deployment.


### Phase 2 administration and evidence continuation

The administrator account list now loads same-college accounts through a callable that checks trusted Auth claims. Name, email, role and account-status filters apply to loaded pages; use Load more to search later pages. Per-account history combines available account-status and membership audit records. Profiles without matching trusted membership are omitted. Legacy account controls remain unchanged, and the list exposes whether Firebase Auth is disabled so administrators can investigate discrepancies.

For a failed or interrupted account operation, inspect the account's sync state and history, then retry the same requested action with a reason. Firestore suspension remains in force while an activation is being synchronized. Administrators should investigate externally disabled accounts before explicitly reconciling them. Auth and Firestore are not a single transaction; protected super-admin accounts cannot be changed through this workflow. Audit history is currently limited to 200 entries per collection, and older membership records may not contain a reason.

The pending placement review queue can search company and role and display linked government evidence and stored history. The student drive detail also displays history. These records describe registration data, not recruitment authenticity.

FCM push functionality is not implemented: there is no Android Messaging service, device-token lifecycle, push dispatch or delivery testing. Live delivery will additionally need an authorized Firebase project with FCM configured, a compatible Google Play-enabled device or emulator, notification permission and appropriate App Check and IAM configuration. No production configuration or deployment was performed. Device-level end-to-end portal testing remains outstanding. Search and audit interfaces are partial and require pagination, recovery and accessibility review before production use.

Local regression results for this continuation: Android debug build and unit tests passed; 12 Node unit tests passed; Firestore rules and isolated Auth/Firestore/Functions integration suites passed. The integration suite includes same-college account listing, unauthorized audit denial, interrupted account-operation retry, evidence history access and registration concurrency. No device was connected during this continuation, so Android instrumentation and portal UI workflows were not run. Live FCM delivery was not tested.


### Phase 3 interview research work in progress

The student Interview tab accepts company, role, package, hiring type, experience, job description and focus. Placement details can open the form with the available drive information. The existing preparation-kit implementation remains in the repository; this new student flow uses a separate authenticated callable. It runs a Google Search-grounded request and a separate JSON practice request using the existing server-side Gemini secret and retry/quota handling. The parser keeps externally attributed lines only when grounding metadata covers the text and supplies a source; practice is explicitly labeled AI-generated. Public reports remain unverified and a registration record does not establish recruitment authenticity.

Reports, including any supplied job description, are stored under the requesting user's Firestore path. Cache keys include the user and all inputs, expire after seven days, and can be refreshed subject to a per-user limit. Students can reopen stored reports and bookmark or copy questions. The new client does not share private input between users. Firestore rules restrict report reads and bookmark writes to the owner. Review storage retention and Gemini's data handling before production use.

This is not yet the full Phase 3 report: the parser and screen do not guarantee separate company overview, selection rounds, assessment categories, dated recent questions, role-specific technical and HR sections, detailed coding examples, or a seven-day roadmap. Official-company classification, dated experience extraction and complete schema validation are also outstanding. The history list is limited to 50 results. End-to-end Android interaction and the complete new callable have not been live tested.

Local checks passed: Android debug build and unit tests, 16 Node unit tests, the Firestore rules suite, and the isolated Auth/Firestore/Functions integration suite (including private cache authorization). A single bounded direct Gemini grounding smoke request returned HTTP 200 with one grounding source and one support span; this did not validate the new full report workflow or establish the accuracy of a source. No production resources were deployed. The default `gemini-2.5-flash` supports search grounding but is deprecated; according to [Google's model documentation](https://ai.google.dev/gemini-api/docs/models/gemini-2.5-flash), requests are scheduled to be routed to another model from 1 December 2026. Review model migration, response metadata, quota and pricing before deployment.


### Campus placement interview research

New student research requests select an approved, verified placement drive belonging to the student's college. The callable reads company, role, compensation and description from that drive and fixes hiring type to on-campus; arbitrary client-supplied company or hiring-type fields are rejected. Selection uses published opportunities, and the server rechecks the drive before serving even a cached result. The older preparation-kit screen remains available for existing data, but students cannot start new legacy research jobs. Previously saved private reports remain readable.

New version-2 reports use a cache key containing the student, schema version, drive and trusted drive details. Their practice schema requires separate aptitude, reasoning, verbal, programming, coding, technical, HR and seven-day roadmap sections; malformed output fails rather than becoming a misleading report. Coding items require examples and complexity, and technical items require a follow-up. Campus reports and rounds require Gemini grounding support and explicit campus, company and role references. Candidate accounts are third-party and unverified, and model grounding does not independently prove the underlying claim. Dates and institutions are shown only when available; questions are marked recent only with an explicit supported date in the past year. Missing experience and recent-question evidence is shown as unavailable. Official-source classification and institution extraction remain incomplete.

The live HTTP 503 was traced with content-free backend diagnostics to local report validation: Gemini completed the practice response, but a coding item lacked a required text or answer string. The practice request now supplies a provider response schema requiring the same fields that the local validator enforces. An initial schema with array bounds produced a separate provider HTTP 400 INVALID_ARGUMENT; removing those bounds resolved the configuration rejection, while the local validator still requires nonempty sections, complete coding and technical items, and exactly seven roadmap entries. Diagnostics distinguish provider HTTP/configuration failures, timeouts and network errors, malformed JSON and schema failures without logging prompts, responses, sources or credentials. Grounding failures now surface as retryable callable errors instead of silently becoming an empty evidence set. Provider calls remain capped at two attempts and 45 seconds each.

The isolated Auth/Firestore/Functions integration suite subsequently passed with approved-drive cache, unauthorized-role, cross-college student, rejected-drive, arbitrary-company and off-campus rejection cases. This emulator result does not verify Gemini output.

A bounded live local-emulator callable test with a synthetic approved, verified same-college drive returned HTTP 200. It checked all eight sections, seven roadmap items, required coding and technical fields, and matching READY reports in Firestore and the callable response. Provider grounding returned 20 source-associated items; this checks metadata association and campus filtering, not independent truth. The final backend suite passed 20 tests and the Android debug build succeeded. No production resources were deployed. Google lists the default `gemini-2.5-flash` as supporting both Google Search grounding and structured outputs, but it is deprecated and scheduled for automatic routing on 1 December 2026; review that migration before deployment. Advanced official-source classification, institution extraction and comprehensive device testing remain for Phase 5.

### Phase 4 Resume Studio MVP (local)

Students can open Resume Studio from an approved campus drive or the student Resume tab. The server re-reads the selected drive, checks the student's trusted college and role claims and active account status, and uses its company, role, package, job description and skills. Client-supplied company or job-description fields are rejected. The hiring type remains On-Campus. Resume versions live under `users/{uid}/resumeVersions`; only the owner with matching college claims may read them, and all writes use authenticated App Check-enforced callables. Officers and administrators do not receive resume access. Uploaded file bytes are processed transiently and are not retained; deleting a version removes its stored text and analysis.

The Android file picker accepts PDF, DOCX, PNG, JPEG and WebP up to 2 MiB. The backend extracts selectable PDF text with pdfjs-dist and DOCX text with mammoth. Images use the server-side Gemini secret for text extraction. Students may also paste text. Scanned PDFs without enough readable text are rejected with guidance to upload an image or paste text. Extracted text is limited to 30,000 characters and remains untrusted input. A bounded live Gemini image-extraction callable on a synthetic resume image returned HTTP 200 and extracted its Kotlin and SQL text.

The estimated ATS-alignment score is deterministic: required skill overlap 35%, project and experience relevance 25%, job-description keyword overlap 20%, and section completeness 10%. Original layout cannot be assessed reliably from the current extraction, so the 10% formatting component is marked *not assessed* and the other weights are normalized from 90 to 100. Required skills come from the drive's skills and a bounded vocabulary in its description; matches for AI-edited text must also occur in the original resume. This is a transparent heuristic, not an employer ATS score or an interview guarantee. Missing skills remain gaps. Three project recommendations are marked as future work and never inserted into the resume.

Gemini proposes short rewrites of exact snippets already present in the student's resume. Server validation rejects new numbers, unsupported skills and new factual vocabulary; the student reviews and accepts or rejects each suggestion. Students can edit, add, remove and reorder standard sections, preview, save and recalculate drafts, restore the original, clone versions, approve a factual snapshot and export only that approved snapshot. PDFKit and docx generate single-column text documents; automated tests reopened both exports and extracted their text. The editor does not independently verify self-reported qualifications, and restrictive AI validation may reject useful paraphrases. Production retention policy, accessibility and complete device workflows remain deferred.

Local verification: the Firebase Functions unit suite passed 27 tests; Firestore rules emulator passed 14 tests; isolated Auth/Firestore/Functions resume workflow passed same-college, cross-user, officer, rejected-drive, history, approval, export, clone and delete checks. A bounded live Gemini optimization call on a synthetic resume returned HTTP 200 with one validated suggestion. Android debug build and unit tests passed. A synthetic manual summary edit changed the same-method score from 87 to 89 while matched skills stayed Kotlin, SQL and Android. No production resources or billing were changed. Review configured Gemini model migration and data-handling terms before deployment; comprehensive device testing remains for Phase 5.

The added DOCX parser was updated to mammoth 1.13.0 after the dependency audit found a fixed directory-traversal advisory in the earlier version. A production dependency audit still reports nine moderate advisories in the existing Firebase Admin/Functions dependency tree; major-version upgrades and regression review remain deployment work. No high or critical production-dependency advisory was reported by that audit.

### Phase 5 integration and release assessment (28 November 2026)

The student portal covers approved campus drives, registrations, company registry evidence, private interview reports and Resume Studio. The officer portal covers drafts, submission, registration management and closure/cancellation. The administrator portal covers membership decisions, drive evidence review, account controls and audit. Government CIN/name lookup runs in server-side Functions with bounded cache and source metadata; it does not certify a recruitment offer. Interview research reads a same-college approved drive, makes separate Google Search-grounded and structured JSON requests, validates all eight practice sections, and stores a private report. Resume Studio extracts PDF/DOCX/image or pasted text, calculates a deterministic alignment estimate, validates AI suggestions, requires student approval, and exports the approved edited snapshot. Future project recommendations are never inserted as completed work.

Firebase Authentication custom claims provide trusted college and role; Firestore rules scope profiles, opportunities, notifications, reports and resume versions; App Check guards callables. The main collections include `users`, `colleges`, `membershipRequests`, `accountControls`, `placementDrives`, `verificationRequests`, `opportunities`, `placementRegistrations`, `notifications`, `governmentCompanyRegistry`, `researchJobs`, `preparationKits`, and user subcollections for interview reports and resume versions. New server-only collections `deviceTokens` and `notificationDispatch` hold FCM tokens and dispatch state. Clients cannot read or write them. `accountDeletionRequests` records an authenticated user's deletion request for administrator action; it does **not** automatically erase data.

FCM now has an Android Messaging service, token registration/refresh, notification channel and permission request, foreground display, background system delivery and tap navigation. Auth state changes register the current token; logout requests server removal and deletes the local token. The backend accepts token registration only from authenticated active accounts, hashes token document IDs, supports multiple device tokens per user, checks recipient Auth claims and account controls, dispatches through Admin Messaging, removes invalid tokens, caps provider retries and deduplicates notification events. Approved/new, changed, cancelled/closed drives, membership decisions, registration updates and configured next-day deadlines create in-app records before push delivery. Actual delivery, permission behavior, taps and account switching still require an authorized configured Firebase project and a Google Play-enabled device; mocked delivery tests are not proof of live FCM.

The account screen provides a backend-scoped college search by name/email, trusted role and account status with bounded pagination; operations and membership history remain available through the account audit callable. Manual evidence review uses the government registry snapshot and source history. Long-term audit pagination, a complete company-review history and general failed-operation reconciliation UI remain limited. No destructive legacy migration or automatic suspension is performed.

Interview evidence now rejects unsafe source links, distinguishes links on the drive-listed company domain from public reports, accepts an institution only when explicitly named in the supported claim, and accepts only valid nonfuture reported dates. A drive-listed domain is labeled as unverified ownership; an independent official-company classification remains unavailable without a trusted domain source. It still does not independently verify a source's content. AI practice remains explicitly separate from sourced candidate claims. The default server model remains configurable as `gemini-2.5-flash`; Google's [deprecation schedule](https://ai.google.dev/gemini-api/docs/deprecations) says it routes to `gemini-3.5-flash-lite` on 1 December 2026. Google's [model page](https://ai.google.dev/gemini-api/docs/models/gemini-3.5-flash-lite) lists image input, Search grounding and structured output support, but its [pricing](https://ai.google.dev/gemini-api/docs/pricing) says Gemini 3.x API Search grounding is unavailable on the free tier. A paid project has 5,000 shared monthly search requests at no tool charge before per-search charges; model tokens may also be billed. Do not change model or billing for production until the exact project tier, grounding metadata, response schema and bounded live call are validated. Existing separate grounding and JSON calls and strict response validation remain in place.

Local development: install Android Studio with its JBR, Android SDK 37, Node and npm; run `npm ci` under `functions`, then `npm test`. Run `./gradlew.bat :app:assembleDebug :app:testDebugUnitTest` from the root. Set `-PuseFirebaseEmulators=true` for isolated Android emulator use. For rules tests from `functions`, put a Java 21+ `bin` first on `PATH`, then run `./node_modules/.bin/firebase.cmd emulators:exec --only firestore,auth --config ../firebase.verification-test.json --project demo-placeverify "node tests/rules.cjs"`. The same config with all emulators runs `node tests/verification-emulator.cjs` and `node tests/resume-emulator.cjs`. These use the `demo-placeverify` project and synthetic accounts. Keep `GEMINI_API_KEY` and `DATA_GOV_API_KEY` in server-side Firebase secrets or ignored local secret configuration; never put them in Android sources, `google-services.json` or committed files. Existing smoke scripts use the isolated emulators and bounded requests; run them only with authorized credentials and confirmed quota.

The app targets SDK 37, which exceeds Google's [2026 Play target requirement](https://support.google.com/googleplay/android-developer/answer/11926878). For release, review notification permission, App Check Play Integrity, external links, account deletion request handling, and AI-generated-content labels. The app collects account/profile, college membership, academic/registration, notification, interview and resume data in Firebase; resume text and drive context are sent server-side to Gemini for requested AI processing. Uploaded file bytes are processed transiently; stored resume versions retain extracted text and analysis until deleted. FCM sends a device token and notification content to Google. A real privacy policy, retention/deletion process, and [Data Safety](https://support.google.com/googleplay/android-developer/answer/10787469) declarations must describe the deployed behavior. [Google Play account-deletion rules](https://support.google.com/googleplay/android-developer/answer/13327111) require an in-app and web deletion route; the current request queue needs an operator procedure and public web path before submission. Do not publish a policy or Play declarations based on this README alone.

Production setup still requires an authorized Firebase project, Auth providers and custom-claim provisioning, rules/index deployment, Functions IAM/App Check, FCM API/project configuration, server secrets, government dataset terms and attribution, Gemini tier and quota review, monitoring and cost ceilings. Review Firebase Functions, Firestore reads/writes, Scheduler, FCM and Gemini pricing with the actual project before enabling billing. No production resource was changed in Phase 5.

Release commands: `./gradlew.bat :app:assembleRelease` creates a local release APK and `./gradlew.bat :app:bundleRelease` creates a local AAB. The checked-in project has no private signing key or release keystore configuration. The owner must create and securely store a keystore, configure signing outside source control, build a signed AAB, verify its certificate/package/version, provide a privacy-policy and account-deletion URL, complete Play Data Safety/content declarations, test on real devices, and submit in Play Console. An unsigned release artifact is not publishable. Version code/name are currently `1` / `1.0` and must be chosen for the first actual release.
