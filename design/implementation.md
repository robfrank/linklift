# Baseline Implementation

The backend as built: where the code lives, how it is assembled, how it is built and tested, and how the older documents in the repository relate to this baseline. Behaviour is owned by `requirements.md`; mechanism by `specifications.md`.

## Module and package layout {#module-layout}

One Maven module at the repository root (`pom.xml`, artifact `linklift`). Java sources: 200 files under `src/main/java`.

<!-- verify: find src/main/java -name '*.java' | wc -l == 200 -->

| Path                                                               | Contents                                                                                                              | Requirements                           |
| ------------------------------------------------------------------ | --------------------------------------------------------------------------------------------------------------------- | -------------------------------------- |
| `src/main/java/it/robfrank/linklift/Application.java`              | entry point and manual wiring                                                                                         | RQ-001, NF-003                         |
| `src/main/java/it/robfrank/linklift/config/`                       | `WebBuilder` (routes, plugins), `DatabaseInitializer`, `SecureConfiguration`, unused `SecurityConfiguration`          | RQ-002..RQ-005, RQ-150..RQ-153, RQ-160 |
| `src/main/java/it/robfrank/linklift/adapter/in/web/`               | Javalin controllers, `error/` (`ErrorResponse`, `GlobalExceptionHandler`), `security/` (filters, context accessor)    | RQ-010..RQ-125, RQ-130, RQ-131         |
| `src/main/java/it/robfrank/linklift/adapter/out/persistence/`      | ArcadeDB repositories, mappers, port adapters                                                                         | RQ-034, RQ-160..RQ-164                 |
| `src/main/java/it/robfrank/linklift/adapter/out/ai/`               | Ollama embedding, question-answer and (unwired) collection-summary adapters                                           | RQ-070, RQ-082                         |
| `src/main/java/it/robfrank/linklift/adapter/out/http/`             | `HttpContentDownloader`, `JsoupContentExtractor`                                                                      | RQ-050..RQ-056                         |
| `src/main/java/it/robfrank/linklift/adapter/out/content/`          | `SimpleTextSummarizer`                                                                                                | RQ-055                                 |
| `src/main/java/it/robfrank/linklift/adapter/out/security/`         | `BCryptPasswordSecurityAdapter`, `JwtTokenAdapter`                                                                    | RQ-014, RQ-019                         |
| `src/main/java/it/robfrank/linklift/adapter/out/event/`            | `SimpleEventPublisher`                                                                                                | RQ-140                                 |
| `src/main/java/it/robfrank/linklift/application/domain/model/`     | records and enums (`Link`, `Content`, `User`, `AuthToken`, `Collection`, `Note`, `Tag`, `LinkPage`, `GraphData`, ...) |                                        |
| `src/main/java/it/robfrank/linklift/application/domain/service/`   | use-case implementations                                                                                              |                                        |
| `src/main/java/it/robfrank/linklift/application/domain/event/`     | domain events                                                                                                         | RQ-141                                 |
| `src/main/java/it/robfrank/linklift/application/domain/exception/` | `LinkLiftException` hierarchy, `ErrorCode`                                                                            | RQ-132                                 |
| `src/main/java/it/robfrank/linklift/application/port/in/`          | 34 `*UseCase` interfaces plus command and query records                                                               |                                        |
| `src/main/java/it/robfrank/linklift/application/port/out/`         | 22 output-port interfaces                                                                                             |                                        |
| `src/main/resources/schema/`                                       | 12 ordered SQL scripts                                                                                                | RQ-160..RQ-164                         |
| `src/main/resources/logback.xml`                                   | JSON console logging                                                                                                  | NF-006                                 |
| `src/test/java/it/robfrank/linklift/`                              | 72 test classes                                                                                                       | see the Testing section                |

<!-- verify: ls src/main/java/it/robfrank/linklift/application/port/in/ | grep -c 'UseCase.java$' == 34 -->
<!-- verify: ls src/main/java/it/robfrank/linklift/application/port/out/ | grep -c '.java$' == 22 -->
<!-- verify: ls src/main/resources/schema/ | grep -c '.sql$' == 12 -->
<!-- verify: find src/test -name '*Test.java' | wc -l == 72 -->

## Wiring {#wiring}

`Application.start(port)` runs, in order: `DatabaseInitializer.initializeDatabase()` (RQ-160); one shared `RemoteDatabase`; repositories and their port adapters; the BCrypt and JWT adapters (the JWT secret is a static field initialised from `SecureConfiguration`, RQ-150); one shared `HttpClient` with the connect timeout of RQ-050; the downloader, extractor, summarizer and Ollama embedding adapter; a fixed thread pool sized to `Runtime.availableProcessors()`; the `SimpleEventPublisher`; the services; the event subscriptions (RQ-141); the controllers; and finally `WebBuilder` with every controller, then `app.start(port)`. The same `LinkPersistenceAdapter` instance serves as `LoadLinksPort`, `SaveLinkPort`, `UpdateLinkPort` and `DeleteLinkPort`; the same `ContentPersistenceAdapter` serves `LoadContentPort` and `SaveContentPort`; `AuthenticationService` is passed twice to `AuthenticationController` as both use cases. See ADR `adr/001-hexagonal-architecture-manual-wiring.md`.

## Build and run {#build}

| Command                   | Effect                                                                                          | Requirement |
| ------------------------- | ----------------------------------------------------------------------------------------------- | ----------- |
| `mvn clean package`       | compile (release 25), run tests, build the shaded JAR in `target/`                              | NF-001      |
| `mvn package -DskipTests` | shaded JAR without tests                                                                        | NF-001      |
| `mvn test`                | run every `*Test` class, including `VectorSearchE2ETest`; needs Docker                          | NF-008      |
| `mvn verify`              | what CI runs (`.github/workflows/ci.yml`), followed there by `mvn package -DskipTests -Pdocker` |             |
| `mvn jacoco:report`       | coverage report (the jacoco plugin is bound in `pom.xml`)                                       |             |
| `mvn rewrite:run`         | OpenRewrite recipes from `rewrite.yml` (CI workflow `.github/workflows/clean-code.yml`)         |             |
| `docker-compose up -d`    | ArcadeDB, Ollama, model pull, API and webapp (`operational-guides/local-run.md`)                |             |

Surefire and failsafe run with `--enable-preview`. Maven profiles in `pom.xml` are `native`, `docker` and `macos`; there is no profile that includes or excludes tests.

<!-- verify: grep -c 'e2e-tests' pom.xml == 0 -->

## Testing {#testing}

The suite has 500 `@Test` methods across the 72 test classes (count of lines holding only the `@Test` annotation). One test class also uses parameterised, repeated or dynamic tests, which this count leaves out.

<!-- verify: grep -rlE '@ParameterizedTest|@TestFactory|@RepeatedTest' src/test | wc -l == 1 -->
<!-- verify: grep -rhE '^[[:space:]]*@Test[[:space:]]*$' src/test | wc -l == 500 -->

| Kind             | Mechanism                                                                                                                                                                                                              | Examples                                                                                                        |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------- |
| Domain model     | plain JUnit 6 + AssertJ                                                                                                                                                                                                | `AuthTokenTest`, `LinkTest`, `SecurityContextTest`                                                              |
| Service unit     | Mockito for ports; `FakeEmbeddingGenerator` (deterministic vectors) where embeddings matter                                                                                                                            | `NewLinkServiceTest`, `DownloadContentServiceTest`, `SearchContentServiceTest`, `BackfillEmbeddingsServiceTest` |
| Controller       | `JavalinTest` against a Javalin app registering the controller and `GlobalExceptionHandler`, use cases mocked                                                                                                          | `NewLinkControllerTest`, `ListLinksControllerTest`, `CollectionControllerTest`                                  |
| Security filters | `JavalinTest` with the real filters                                                                                                                                                                                    | `SecurityIntegrationTest`                                                                                       |
| Persistence      | Testcontainers ArcadeDB (`ArcadeDbContainer`, image `arcadedata/arcadedb-headless` at the client library's version); schema from `DatabaseInitializer.initializeSchema`; fresh database per test in `ArcadeDbTestBase` | `ArcadeLinkRepositoryTest`, `ArcadeTagRepositoryTest`, `GraphOperationsTest`                                    |
| Outbound HTTP    | WireMock                                                                                                                                                                                                               | `HttpContentDownloaderTest`, `OllamaEmbeddingAdapterTest`, `OllamaCollectionSummaryAdapterTest`                 |
| End to end       | Testcontainers ArcadeDB and real auth stack                                                                                                                                                                            | `AuthenticationIntegrationTest`                                                                                 |
| Vector E2E       | Testcontainers ArcadeDB plus `OllamaContainer` (`ollama/ollama:latest`, pulls `all-minilm:l6-v2`)                                                                                                                      | `VectorSearchE2ETest`                                                                                           |

Testcontainers is used by 11 test sources.

<!-- verify: grep -rl '@Testcontainers' src/test | wc -l == 11 -->

`FakeEmbeddingGenerator` lives in `src/test/java/it/robfrank/linklift/adapter/out/ai/FakeEmbeddingGenerator.java`; `ArcadeDbTestBase` and `ArcadeDbContainer` live in `src/test/java/it/robfrank/linklift/testcontainers/`. No test class targets `NoteController`, `TagController`, `AdminController` or `SearchContentController` directly.

<!-- verify: find src/test -name 'NoteControllerTest.java' -o -name 'TagControllerTest.java' -o -name 'AdminControllerTest.java' -o -name 'SearchContentControllerTest.java' | wc -l == 0 -->

The requirement-to-test mapping is in `requirement-checklist.md`.

## Known gaps observed while baselining {#known-gaps}

These are read from the code and were not exercised at run time; each is a candidate for a future delta, not a requirement.

- Content refresh inserts a second `Content` vertex for a `linkId` that is UNIQUE (`specifications.md#content-download`).
- `004_initial_data.sql` inserts roles and the system user without existence guards and is re-applied at every start (RQ-160); its behaviour against an existing database is untested (every persistence test starts from a fresh database).
- `Tag(name)` is UNIQUE besides `Tag(name, userId)` (RQ-162), which may stop a second user creating a tag name another user already has.
- The related-links graph fallback traverses `hasTag` while tags are stored on `HasTag` (`specifications.md#related-links`).
- `BackfillEmbeddingsService` neither updates nor marks failed a record whose text is blank but non-null, and its loop reloads such records (RQ-076).
- Extracted page URLs are never persisted on the Link, and a re-download that finds no URLs keeps stale `linksTo` edges (RQ-056).
- Registration with a null or blank `username`, `email` or `password` fails inside the `CreateUserCommand` constructor during `ctx.bodyAsClass`; how Jackson and Javalin wrap that `IllegalArgumentException`, and so which handler of RQ-131 answers, was not determined from the code (RQ-012).
- `config/deploy.yml` sets no `LINKLIFT_JWT_SECRET` (`operational-guides/deploy.md`).

## Relationship to legacy documents {#relationship-to-legacy-documents}

Status vocabulary: _still accurate_; _historical plan_ (a plan or progress note whose work is finished or abandoned, kept for history, not a description of the system); _partially accurate_ (describes the system with specific errors); _conflicts with code_. Where a legacy statement is still true, the requirement that now owns it is named. Frontend-only documents (`FRONTEND_ARCHITECTURE_REFACTOR_PLAN.md`, `FRONTEND_REFACTOR_IMPLEMENTATION_PLAN.md`) are covered by the webapp root.

<!-- external-ref -->

The root `CLAUDE.md` exists in the main checkout but is not tracked in this repository, so it is listed by name only.

| Document                                        | Area                    | Status                                      | Superseded by                                                 |
| ----------------------------------------------- | ----------------------- | ------------------------------------------- | ------------------------------------------------------------- |
| root CLAUDE.md (untracked)                      | overview, API, commands | conflicts with code                         | RQ-010, RQ-015, RQ-030, RQ-059, RQ-073, RQ-090, NF-008        |
| `ARCHITECTURE.md`                               | layering                | partially accurate                          | NF-002, NF-003, `specifications.md#layering`                  |
| `DEVELOPER_GUIDE.md`                            | setup, API examples     | partially accurate                          | NF-001, RQ-026, `operational-guides/local-run.md`             |
| `CONTRIBUTING_TESTS.md`                         | tests                   | partially accurate                          | NF-008, `#testing`                                            |
| `README.md`                                     | overview, API, config   | conflicts with code                         | RQ-026, RQ-036, RQ-152, `operational-guides/configuration.md` |
| `SECURITY.md`                                   | JWT secret              | partially accurate                          | RQ-150, RQ-151                                                |
| `ROADMAP.md`                                    | roadmap                 | historical plan                             |                                                               |
| `FEATURE_ROADMAP.md`                            | roadmap                 | historical plan                             |                                                               |
| `OLLAMA_DEPLOYMENT_PLAN.md`                     | deploy                  | historical plan                             | RQ-152, `operational-guides/deploy.md`                        |
| `VECTOR_SEARCH_IMPLEMENTATION_PLAN.md`          | vector search           | historical plan                             | RQ-070..RQ-073, RQ-163                                        |
| `VECTOR_SEARCH_FIXES_PLAN.md`                   | vector search           | historical plan                             | RQ-075, RQ-076                                                |
| `TEST_REFACTORING_PLAN.md`                      | tests                   | historical plan                             | `#testing`                                                    |
| `PHASE1_COMPARISON.md`                          | tests                   | historical plan                             |                                                               |
| `PHASE3_PROGRESS.md`                            | tests                   | historical plan                             |                                                               |
| `528-testcontainers-infrastructure.md`          | tests                   | historical plan                             | `#testing`                                                    |
| `529-refactor-service-tests.md`                 | tests                   | historical plan                             | `#testing`                                                    |
| `530-optional-e2e-tests.md`                     | tests                   | historical plan, conflicts with code        | NF-008                                                        |
| `conductor/product.md`                          | product vision          | partially accurate                          |                                                               |
| `conductor/tech-stack.md`                       | versions                | conflicts with code                         | NF-001, `#build`                                              |
| `conductor/tracks/collections_20260206/spec.md` | collections             | partially accurate (spec only partly built) | RQ-100..RQ-106                                                |
| `conductor/archive/auth_flow_20260205/spec.md`  | auth                    | historical plan                             | RQ-010..RQ-023                                                |

### Concrete conflicts {#legacy-conflicts}

Each line is a legacy statement the code contradicts; the code is authoritative.

- Root CLAUDE.md, API table: lists `/api/v1/user/register` and `/api/v1/user/authenticate`, `GET /api/v1/link/:id`, `GET /api/v1/content/:id`, `POST /api/v1/search` and `/api/v1/related/:id`. The routes are `/api/v1/auth/*` (RQ-010, RQ-015), no get-link-by-id route exists, content is `/api/v1/links/{linkId}/content` (RQ-059), search is `GET` (RQ-073) and related links is `/api/v1/links/{linkId}/related` (RQ-090). The table omits notes, tags, graph, ask, status, admin and `/metrics`.
- Root CLAUDE.md, tech stack: names Javalin 7.0.1 and ArcadeDB 26.3.1; `pom.xml` pins newer versions (`javalin.version`, `arcadedb.version`).
- Root CLAUDE.md, `CONTRIBUTING_TESTS.md`, `README.md`, `530-optional-e2e-tests.md`: E2E tests gated behind `-Pe2e-tests` and excluded from `mvn test`. No such profile exists and `VectorSearchE2ETest` runs in the default suite (NF-008).
- Root CLAUDE.md: `docker-compose -f docker-compose-backend.yml`. The file does not exist; only `docker-compose.yml` does.
- Root CLAUDE.md: "Ollama embedding/summary adapters". Content summaries come from the extractive `SimpleTextSummarizer` (RQ-055); `OllamaCollectionSummaryAdapter` is not wired (`specifications.md#layering`).
- Root CLAUDE.md: `ArcadeDbTestBase` placed with the integration tests. It lives in the `testcontainers` test package (`#testing`).
- `README.md`, `DEVELOPER_GUIDE.md`, `ARCHITECTURE.md`, `ROADMAP.md`: Java 17, 17+ or 24. The compiler release is 25 (NF-001).
- `README.md`, `DEVELOPER_GUIDE.md`, `ARCHITECTURE.md`, `conductor/tech-stack.md`: JUnit 5; `conductor/tech-stack.md` also Javalin 6.7.0 and ArcadeDB 25.12.1. `pom.xml` uses JUnit 6 and newer Javalin and ArcadeDB.
- `README.md`, `DEVELOPER_GUIDE.md`: ArcadeDB images 25.6.1 or 25.7.1 and curl examples without a bearer token. `docker-compose.yml` pins 26.11.1 and every `/api/v1/*` route except auth requires a token (RQ-026).
- `README.md`: API section lists `/up` and two link endpoints; the surface is the table in `specifications.md#http-surface`.
- `README.md`: JWT secret "auto-generated (dev)". It is generated only when the development check of RQ-151 holds; otherwise startup fails (RQ-150).
- `SECURITY.md`: development secret "deterministic per installation". It mixes in random bytes at each process start, so tokens do not survive a restart (RQ-150). The document also omits that logout revokes nothing (RQ-023) and that permissions are fixed in code (RQ-025).
- `CONTRIBUTING_TESTS.md`, `PHASE1_COMPARISON.md`: vector index type `LSM_TREE`. The index is `LSM_VECTOR` (RQ-163).
- `ARCHITECTURE.md`, `DEVELOPER_GUIDE.md`: Spring-style samples (`@Service`, `@RestController`, `@PutMapping`) and a Spring extension recommendation. There is no Spring; wiring is manual (NF-003). The `ARCHITECTURE.md` package tree shows two controllers; there are fourteen controller classes plus the error and security packages.
- `VECTOR_SEARCH_IMPLEMENTATION_PLAN.md`, `OLLAMA_DEPLOYMENT_PLAN.md`: default model `nomic-embed-text` (768 dimensions). The default is `all-minilm:l6-v2` with 384 dimensions, and a dimension mismatch only logs a warning (RQ-071, RQ-152).
- `OLLAMA_DEPLOYMENT_PLAN.md`: arcadedb-headless 25.12.1 and `ollama:latest` accessories. `config/deploy.yml` pins newer images by digest.
- `conductor/product.md`: team collaboration and link sharing. All data is per user (`specifications.md#cross-cutting`).
- `conductor/tracks/collections_20260206/spec.md`: rename, bulk add, merge and an Ollama "Generate Summary" action. None has a route (RQ-106).
- `ROADMAP.md`: collections backend "Create only". List, get, delete and membership routes exist (RQ-100 to RQ-105).

<!-- verify: find . -maxdepth 1 -name 'docker-compose-backend.yml' | wc -l == 0 -->
<!-- verify: ls src/main/java/it/robfrank/linklift/adapter/in/web/ | grep -c 'Controller.java$' == 14 -->

## Fix the red backend build (prettier, Testcontainers image, graph 401 test) (`fix-backend-build`)

## Delta Implementation: Fix the red backend build

### Resolved Document Set

<!-- GENERATED by scripts/gen-docs.py from the manifest and this delta's files; the one Resolved Document Set of a pinned delta. Do not edit. Regenerate with: python3 scripts/gen-docs.py <design-root> <slug> -->

- Baseline: `design/requirements.md`, `design/specifications.md`, `design/implementation.md`
- Delta Requirements: `design/archive/fix-backend-build/requirements.md`
- Delta Specifications: `design/archive/fix-backend-build/specifications.md`
- Delta Requirement Checklist: `design/archive/fix-backend-build/requirement-checklist.md`
- Rounds:
  - `ROUND-00`: `design/archive/fix-backend-build/phases/round-00-toolchain.md`
- Footprint (from the manifest):
  - assumes: `RQ-026`, `RQ-045`
  - changes: `NF-008` (modify), `NF-FBB-001` (add)
- Development Rules: `java-developer`
- Project Standards: CLAUDE.md

### Module & File Layout

| File | Responsibility | Key Functions | Entry Points |
|------|----------------|---------------|--------------|
| `src/test/java/it/robfrank/linklift/adapter/in/web/LoopbackJavalin.java` <!-- planned-artifact --> | Bind a JavalinTest app to loopback, then run it (spec `#loopback-test-apps`) | `test(Javalin, TestCase)` | JavalinTest-based tests |
| `src/test/java/it/robfrank/linklift/adapter/in/web/LoopbackJavalinTest.java` <!-- planned-artifact --> | Tests the helper (rows `T-loopback-helper`, `T-loopback-stray-listener`) | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/AuthenticationControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/CollectionControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/DeleteContentControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/GetRelatedLinksControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/LinkControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/ListLinksControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/NewLinkControllerTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/ObservabilityTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/security/SecurityIntegrationTest.java` | Call `LoopbackJavalin.test`; drop the `JavalinTest` import | — | Surefire |
| `src/test/java/it/robfrank/linklift/testcontainers/ArcadeDbContainer.java` | Full ArcadeDB image (spec `#test-container-image`) | — | `ArcadeDbTestBase` |
| `src/test/java/it/robfrank/linklift/config/DatabaseInitializerTest.java` | Full ArcadeDB image | — | Surefire |
| `src/test/java/it/robfrank/linklift/integration/AuthenticationIntegrationTest.java` | Full ArcadeDB image | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/out/persistence/ArcadeAuthTokenRepositoryTest.java` | Full ArcadeDB image at the library version | — | Surefire |
| `CLAUDE.md` | Controller-test line names `LoopbackJavalin.test` (spec `#loopback-test-apps`) | — | — |
| `src/test/java/it/robfrank/linklift/adapter/in/web/AskControllerTest.java` | prettier layout (spec `#java-formatting`) | — | Surefire |
| `src/test/java/it/robfrank/linklift/application/domain/service/AskQuestionServiceTest.java` | prettier layout | — | Surefire |

No file under `src/main` is in the plan. Supersedes baseline "image `arcadedata/arcadedb-headless` at the client library's version" (`implementation.md#testing`, Persistence row): the image is `arcadedata/arcadedb` at the client library's version (NF-008).

### Implementation Rounds

| Round ID  | File | Summary | Goal | Requirement IDs | Depends on |
|-----------|------|---------|------|-----------------|------------|
| `ROUND-00` | `phases/round-00-toolchain.md` | `summaries/round-00-toolchain-summary.md` | Every java-developer gate except lint, which the owner runs, green: prettier layout for the Ask tests, the full image, loopback test apps | `NF-008`, `NF-FBB-001` | none |

### Testing Plan

Behavioral, per the java-developer rule. This table is the only place the delta's tests are stated. The gate commands are the rule's `### Gate Commands`; the local build commands are in `CLAUDE.md` § Build & Run Commands.

| Test | Requirement IDs | Case | Assertion |
|------|-----------------|------|-----------|
| `T-format-check` | `NF-FBB-001` | java-developer `format-check` gate over `src/main/java src/test/java` | exits 0; prints no file |
| `T-image-sources` | `NF-008` | `grep -rn -e arcadedb-headless -e arcadedata/arcadedb:latest src/test/java` | no match |
| `T-image-full` | `NF-008` | `grep -rn 'arcadedata/arcadedb:" + Constants.getRawVersion()' src/test/java` | at least one match in each of `ArcadeDbContainer`, `DatabaseInitializerTest`, `AuthenticationIntegrationTest`, `ArcadeAuthTokenRepositoryTest` |
| `T-loopback-helper` | `NF-008` | `LoopbackJavalinTest`: run an app with one `GET /ping` route through `LoopbackJavalin.test` | inside the test case the Jetty `ServerConnector` host is `127.0.0.1` and `client.get("/ping")` answers 200 with body `pong` |
| `T-loopback-stray-listener` | `NF-008` | `LoopbackJavalinTest`: inside `LoopbackJavalin.test` with the `/ping` app, bind a reuse-address `ServerSocket` on `127.0.0.1` at `app.port()` that answers any request 404, then `client.get("/ping")` | the bind fails with `BindException`, or `/ping` answers 200 `pong` |
| `T-loopback-callers` | `NF-008` | `grep -rn 'JavalinTest.test(' src/test/java`; `grep -rl 'import io.javalin.testtools.JavalinTest;' src/test/java` | each: exactly one match, in `src/test/java/it/robfrank/linklift/adapter/in/web/LoopbackJavalin.java` <!-- planned-artifact --> |
| `T-graph-401-full-suite` | `NF-008`, `RQ-026` | `ListLinksControllerTest.getGraph_shouldReturn401_whenUserNotAuthenticated` in each of three consecutive full `./mvnw test` runs | passes (401, message `Unauthorized access`); a 404: spec `#loopback-test-apps` |
| `T-full-suite` | `NF-008` | java-developer `test` gate with Docker running (an Ollama-pull failure: round 00 § Gates) | exit 0; Surefire reports 0 failures and 0 errors |

Delta acceptance: every row of the round 00 gate table except lint, which the owner runs, reads green locally. CI's `build` job runs `mvn -ntp verify`, which includes `VectorSearchE2ETest`'s Ollama pull, so CI going green after merge is the user's observation, not this delta's acceptance.

## Remove the Mergify configuration (`remove-mergify`)

## Delta Implementation: Remove the Mergify configuration

### Resolved Document Set

<!-- GENERATED by scripts/gen-docs.py from the manifest and this delta's files; the one Resolved Document Set of a pinned delta. Do not edit. Regenerate with: python3 scripts/gen-docs.py <design-root> <slug> -->

- Baseline: `design/requirements.md`, `design/specifications.md`, `design/implementation.md`
- Delta Requirements: `design/archive/remove-mergify/requirements.md`
- Delta Requirement Checklist: `design/archive/remove-mergify/requirement-checklist.md`
- Footprint (from the manifest):
  - assumes: none
  - changes: `NF-RM-001` (add)
- Development Rules: none
- Project Standards: CLAUDE.md

### Module & File Layout

| File | Responsibility | Key Functions | Entry Points |
|------|----------------|---------------|--------------|
| `.mergify.yml` | Deleted: the only Mergify configuration in the repository (`NF-RM-001`) | — | — |

No other file changes: application code, `.github/workflows/` and the Dependabot configuration stay as they are; `.github/workflows/merge-dependabot.yml` is kept on purpose (intent Amendment 1, `NF-RM-001`), protected by `T-ci-untouched`. No source, test or workflow file names Mergify
<!-- verify: grep -rIli mergify --exclude-dir=.git --exclude=.git --exclude-dir=design --exclude-dir=.pa --exclude-dir=node_modules --exclude=.mergify.yml . | wc -l == 0 -->
(blind spot: repository settings and installed GitHub Apps live outside the tree; `webapp/node_modules` is skipped).

The removal reverses nothing a test encodes: the search above covers `src/test/` and `webapp/` sources.

### Implementation Rounds

| Round ID  | File | Summary | Goal | Requirement IDs | Depends on |
|-----------|------|---------|------|-----------------|------------|
| `ROUND-01` | — | — | Single-file change; no round document is needed | `NF-RM-001` | none |

### Testing Plan

This table is the only place the delta's tests are stated. The change deletes one YAML file and has no build or test step of its own; the check is a repository-tree assertion run at apply time.

| Test | Requirement IDs | Case | Assertion |
|------|-----------------|------|-----------|
| `T-no-mergify-config` | `NF-RM-001` | After the change, probe each Mergify configuration location `NF-RM-001` names at the repository root | none of them exists (`test ! -e` exits 0 for each) |
| `T-ci-untouched` | `NF-RM-001` | The change touches only the Mergify file; `.github/workflows/merge-dependabot.yml` is neither deleted nor edited | `git diff --name-only <pre-impl>..HEAD -- . ':!design'` lists exactly `.mergify.yml` |

Delta-specific acceptance: the first pull request opened after the merge shows no `Mergify Merge Queue` or `Summary` check (observed on GitHub; depends on the user uninstalling the app or Mergify finding no configuration).

## Serve the frontend from the API container (`serve-frontend-from-api`)

## Delta Implementation: Serve the frontend from the API container

### Resolved Document Set

<!-- GENERATED by scripts/gen-docs.py from the manifest and this delta's files; the one Resolved Document Set of a pinned delta. Do not edit. Regenerate with: python3 scripts/gen-docs.py <design-root> <slug> -->

- Baseline: `design/requirements.md`, `design/specifications.md`, `design/implementation.md`
- Delta Requirements: `design/archive/serve-frontend-from-api/requirements.md`
- Delta Specifications: `design/archive/serve-frontend-from-api/specifications.md`
- Delta Requirement Checklist: `design/archive/serve-frontend-from-api/requirement-checklist.md`
- Delta Operational Guides: `design/archive/serve-frontend-from-api/operational-guides/configuration.md`, `design/archive/serve-frontend-from-api/operational-guides/deploy.md`
- Footprint (from the manifest):
  - assumes: `RQ-002`, `RQ-004`, `RQ-005`, `RQ-026`, `NF-001`, `NF-007`, `RQ-010`, `RQ-015`, `RQ-021`, `RQ-023`, `RQ-025`, `RQ-030`, `RQ-035`, `RQ-041`, `RQ-042`, `RQ-044`, `RQ-045`, `RQ-059`, `RQ-060`, `RQ-061`, `RQ-073`, `RQ-075`, `RQ-080`, `RQ-090`, `RQ-100`, `RQ-101`, `RQ-102`, `RQ-103`, `RQ-104`, `RQ-110`, `RQ-111`, `RQ-112`, `RQ-120`, `RQ-121`, `RQ-122`, `RQ-123`, `RQ-124`, `RQ-125`, `RQ-130`, `RQ-131`
  - changes: `RQ-003` (modify), `RQ-SFFA-001` (add), `NF-SFFA-001` (add), `doc:operational-guides/deploy#interfaces-and-usage` (modify), `spec:specifications#http-surface` (modify)
- Development Rules: `java-developer`
- Project Standards: CLAUDE.md

### Module & File Layout

| File | Responsibility | Key Functions | Entry Points |
|------|----------------|---------------|--------------|
| `src/main/java/it/robfrank/linklift/config/FrontendBundle.java` <!-- planned-artifact --> | Resolve the bundle directory from the environment value | `fromEnvValue(String)`, `indexFile()` | `Application.start` |
| `src/main/java/it/robfrank/linklift/config/WebBuilder.java` | Static files, `index.html` fallback and the bundle-dependent `/` route | `withFrontend(Optional<FrontendBundle>)`, `build()` | `Application.start`, tests |
| `src/main/java/it/robfrank/linklift/Application.java` | Read `LINKLIFT_WEBAPP_DIR` in the existing start method and pass it to the builder | — | `main` |
| `Dockerfile` | Multi-stage build: webapp, backend JAR, Temurin runtime | — | `kamal deploy`, `docker build .` |
| `Dockerfile.dockerignore` <!-- planned-artifact --> | Keep local build outputs out of the root `Dockerfile`'s build context only | — | `docker build .` |
| `config/deploy.yml` | Kamal proxy host `linklift.arcadebrain.ai` | — | `kamal deploy` |
| `CLAUDE.md` | Add `LINKLIFT_WEBAPP_DIR` to the Environment Variables table | — | — |
| `src/test/java/it/robfrank/linklift/config/FrontendBundleTest.java` <!-- planned-artifact --> | Tests of `FrontendBundle.fromEnvValue` | — | Surefire |
| `src/test/java/it/robfrank/linklift/adapter/in/web/FrontendServingTest.java` <!-- planned-artifact --> | HTTP tests of bundle serving through `LoopbackJavalin.test` | — | Surefire |

Reversal: the plain-text `/` answer becomes conditional on there being no bundle. Test sources asserting that body at the delta's baseline revision: 0 <!-- verify: git grep -l '"LinkLift"' bf70effeca018de21c8207899ba0d06b309654eb -- src/test | wc -l == 0 -->
<!-- blind spot: literal text match in src/test only; a test reading the body through a constant would not match. -->
, and `ObservabilityTest` builds a `WebBuilder` without a bundle, so it keeps today's routes.

### Implementation Rounds

| Round ID  | File | Summary | Goal | Requirement IDs | Depends on |
|-----------|------|---------|------|-----------------|------------|
| `ROUND-01` | — | — | Bundle serving in the backend, the multi-stage image and the Kamal host; no round document is needed | `RQ-003`, `RQ-SFFA-001`, `NF-SFFA-001` | none |

### Testing Plan

Behavioural tests per the java-developer rule (JUnit Jupiter, AssertJ, HTTP-level through `LoopbackJavalin.test`). A "bundle" below is `FrontendBundle.fromEnvValue` of a JUnit `@TempDir` holding `index.html` (a unique marker string), `assets/app.js` <!-- external-ref --> and `api/x.txt` <!-- external-ref -->.

| Test | Requirements | Case | Assertion |
|------|--------------|------|-----------|
| `T-root-bundle` | RQ-003 | `GET /` with a bundle | 200, `Content-Type` starts with `text/html`, body equals the bundle's `index.html` |
| `T-root-no-bundle` | RQ-003 | `GET /` with `withFrontend(Optional.empty())` | 200, body is `LinkLift` |
| `T-spa-fallback` | RQ-SFFA-001 | `GET /collections/42` with a bundle | 200, `text/html`, body equals `index.html` |
| `T-asset` | RQ-SFFA-001 | `GET /assets/app.js` with a bundle | 200, body equals the file's content |
| `T-api-unmatched` | RQ-SFFA-001 | `GET /api`, `GET /api/v1/nope` and `GET /api/x.txt`, each with `Accept: text/html`, against a bundle app and a no-bundle app | every answer is 404, the bundle app's status and body equal the no-bundle app's, and no body contains the marker |
| `T-non-get` | RQ-SFFA-001 | `POST /collections/42` with a bundle | 404, body does not contain the marker |
| `T-no-bundle-404` | RQ-SFFA-001 | `GET /collections/42` without a bundle | 404 |
| `T-anonymous` | RQ-SFFA-001, RQ-026 | builder with `withAuthorizationService` (Mockito-mocked ports) and a bundle, no `Authorization` header: `GET /collections/42` and `GET /assets/app.js` | both 200 with the expected bodies |
| `T-up-metrics` | RQ-002, RQ-004 | `GET /up` and `GET /metrics` with a bundle | `/up` 200 with an empty body; `/metrics` 200 containing `jvm_memory_used_bytes` |
| `T-from-env` | RQ-SFFA-001 | `fromEnvValue` with null, blank, a missing path, a directory without `index.html`, a regular file, and a directory with `index.html` | empty for the first five, a warning naming the value logged (logback `ListAppender`) for the last three of those, present with that directory's real path for the sixth |
| `T-full-suite` | RQ-003, RQ-SFFA-001 | the rule's `test` gate | green, including `ObservabilityTest` (see `test-impact.md`) |
| `T-image-contents` | NF-SFFA-001 | `docker build -t linklift-sffa .` at the repo root, then `docker run --rm --entrypoint sh linklift-sffa -c 'id -un; echo "$LINKLIFT_WEBAPP_DIR"; test -s /app/webapp/index.html && test -s /app/app.jar && java -version'` | build succeeds; prints `appuser` and `/app/webapp`; exit 0; `java -version` reports 25 |
| `T-local-image` | NF-SFFA-001, NF-007 | `./mvnw -q -DskipTests package`, then `docker build -f Dockerfile.local .` at the repo root | build succeeds (its `COPY target/linklift-*.jar` finds the JAR) |
| `T-deploy-config` | NF-SFFA-001 | `git diff` of `config/deploy.yml` against the pre-implementation ref | the only changed line is `proxy.host`, now `linklift.arcadebrain.ai` |

Delta-specific acceptance after deploy (procedure: `operational-guides/deploy.md#frontend-smoke`): `curl -H 'Host: linklift.arcadebrain.ai' http://$HOST_IP/collections/42` returns the app's `index.html`.

## URL-only add link with extracted metadata (`url-only-add-link`)

## Delta Implementation: URL-only add link with extracted metadata

### Resolved Document Set

<!-- GENERATED by scripts/gen-docs.py from the manifest and this delta's files; the one Resolved Document Set of a pinned delta. Do not edit. Regenerate with: python3 scripts/gen-docs.py <design-root> <slug> -->

- Baseline: `design/requirements.md`, `design/specifications.md`, `design/implementation.md`
- Delta Requirements: `design/archive/url-only-add-link/requirements.md`
- Delta Specifications: `design/archive/url-only-add-link/specifications.md`
- Delta Requirement Checklist: `design/archive/url-only-add-link/requirement-checklist.md`
- Rounds:
  - `ROUND-00`: `design/archive/url-only-add-link/phases/round-00-toolchain.md`
- Footprint (from the manifest):
  - assumes: `RQ-031`, `RQ-032`, `RQ-033`, `RQ-034`, `RQ-041`, `RQ-050`, `RQ-053`, `RQ-054`, `RQ-055`, `RQ-058`, `RQ-060`, `RQ-063`, `RQ-064`
  - changes: `RQ-030` (modify), `RQ-UOAL-001` (add), `RQ-UOAL-002` (add), `RQ-UOAL-003` (add)
- Development Rules: `java-developer`, `typescript-developer`
- Project Standards: CLAUDE.md, webapp/CLAUDE.md

### Source Roots

- Java main: `src/main/java`
- Java test: `src/test/java`
- Webapp production and test: `webapp/src`

### Module & File Layout

| File | Responsibility | Key Functions | Entry Points |
| --- | --- | --- | --- |
| `src/main/java/it/robfrank/linklift/adapter/in/web/NewLinkController.java` | Keep LinkRequest components for body deserialization; narrow command construction | `processLink`, record `LinkRequest` | `PUT /api/v1/link` |
| `src/main/java/it/robfrank/linklift/application/port/in/NewLinkCommand.java` | Carry url and userId only | compact constructor | `NewLinkController.processLink` |
| `src/main/java/it/robfrank/linklift/application/domain/service/NewLinkService.java` | Persist a link with null title/description | `newLink` | `NewLinkUseCase` |
| `src/main/java/it/robfrank/linklift/application/domain/service/DownloadContentService.java` | Scoped metadata write-back after successful download | `downloadContentInternal`, `writeBackMetadata` | `downloadContentAsync`, `refreshContent` |
| `src/test/java/it/robfrank/linklift/adapter/in/web/NewLinkControllerTest.java` | Javalin-level url-only endpoint test | `processLink_shouldReturn201_whenLinkIsValid` | JUnit |
| `src/test/java/it/robfrank/linklift/application/domain/service/NewLinkServiceTest.java` | Move command construction to the narrowed shape | command setup | JUnit |
| `src/test/java/it/robfrank/linklift/application/domain/service/DownloadContentServiceTest.java` | Focused write-back, fallback, no-links, refresh and failure tests | captured `updateLink` arguments | JUnit |
| `webapp/src/domain/models/Link.ts` | Narrow `CreateLinkDTO` to `{url}` | `CreateLinkDTO` | form, use case, repository |
| `webapp/src/infrastructure/ui/components/AddLink.tsx` | Render URL-only form and narrow `FormData` | `validateForm`, `handleSubmit` | `/add` |
| `webapp/src/infrastructure/ui/pages/AddLinkPage.tsx` | Narrow submit handler to `{url: string}` | `handleSubmit` | `/add` |
| `webapp/src/infrastructure/ui/components/__tests__/AddLink.test.tsx` <!-- planned-artifact --> | Form fields and validation behavior | RTL render tests | Jest |
| `webapp/src/infrastructure/ui/pages/__tests__/AddLinkPage.test.tsx` <!-- planned-artifact --> | MSW-backed submission and notification behavior | RTL user-event tests | Jest |

A reversal: `NewLinkServiceTest` currently asserts a command carrying title and description; that assertion moves to the url-only contract. `NewLinkControllerTest` currently sends a body carrying title and description; it keeps that body to prove those values are dropped. No test asserts that metadata is written on refresh, so none needs reversing there.

### Implementation Rounds

| Round ID | File | Summary | Goal | Requirement IDs | Depends on |
| --- | --- | --- | --- | --- | --- |
| `ROUND-01` | — | — | Single-pass change across backend add endpoint, download pipeline and webapp add form; no round document is needed | `RQ-030`, `RQ-561`, `RQ-562`, `RQ-UOAL-001`, `RQ-UOAL-002`, `RQ-UOAL-003` | none |

### Testing Plan

- Test entry point: the `test` gates of the declared developer rules (`java-developer`, `typescript-developer`).

| id | requirements | case | assertion |
| --- | --- | --- | --- |
| `T-O1-1` | `RQ-030` | PUT `/api/v1/link` with `{"url":"https://example.com","title":"Ignored","description":"Ignored"}`. seam: `NewLinkUseCase` fake injected through `NewLinkController`'s constructor and captured with `any(NewLinkCommand.class)` (specifications.md#test-seams). | 201 with `{link, status:"Link received"}` — the body deserializes because `LinkRequest` keeps its `title`/`description` components (no mapper override is declared); the captured command carries only url and userId, and the returned Link has null title and null description. |
| `T-O1-2` | `RQ-561`, `RQ-UOAL-002` | Render `/add` with React Testing Library. seam: `none`. | One textbox labelled `URL`; no `Title` or `Description` field and no descriptive-title helper sentence; an empty submit shows `URL is required` and a malformed one shows `Please enter a valid URL`. |
| `T-O1-3` | `RQ-562`, `RQ-UOAL-003` | Enter `https://example.com` and submit `/add`. seam: MSW handler intercepting `PUT /api/v1/link` (specifications.md#test-seams). | The captured request body is exactly `{url:"https://example.com"}`; while pending the URL field and both buttons are disabled and the submit button reads `Adding...`. |
| `T-O1-4` | `RQ-030`, `RQ-561`, `RQ-562`, `RQ-UOAL-002`, `RQ-UOAL-003` | Submit empty and non-absolute URLs, a duplicate URL (409), and a success. seam: MSW handler as in `T-O1-3`. | Nothing is sent for invalid input; duplicate shows `This URL already exists`; success shows `Link added successfully!` then navigates with the RQ-563 delay — each keeps its baseline contract. |
| `T-O2-1` | `RQ-UOAL-001` | Initial-add download whose `ExtractedMetadata.title` is set, then a download whose extraction throws. seam: `ContentDownloaderPort`, `ContentExtractorPort`, `SaveContentPort`, `LoadLinksPort`, `UpdateLinkPort` fakes injected through `DownloadContentService`'s constructor (specifications.md#test-seams). | The captured `updateLink` argument carries the extracted title in the first case and a null title in the second. |
| `T-O2-2` | `RQ-UOAL-001` | (a) metadata description present; (b) no description, extracted `textContent` longer than `[[F-UOAL-desc-fallback-chars]]`; (c) metadata present with blank/null `textContent` while the downloaded content has text longer than `[[F-UOAL-desc-fallback-chars]]`. seam: same fakes as `T-O2-1`. | Persisted description equals the meta description in (a), the first `[[F-UOAL-desc-fallback-chars]]` characters of extracted `textContent` in (b), and the first `[[F-UOAL-desc-fallback-chars]]` characters of the downloaded content's text in (c); never the RQ-055 summary. |
| `T-O2-3` | `RQ-UOAL-001` | Inspect the saved Content after a write-back. seam: `SaveContentPort` fake as in `T-O2-1`. | Content still carries `extractedTitle`, `extractedDescription` and `summary`, and Link/Content JSON field sets stay as RQ-063/RQ-064 declare — no added field or schema change. |
| `T-O2-4` | `RQ-UOAL-001` | Download whose extracted-URL list is empty. seam: same fakes as `T-O2-1`. | `updateLink` is still called with the extracted title and description; the empty-list early return of the existing extracted-URL step stays intact. |
| `T-O2-6` | `RQ-UOAL-001` | Download that fails before content is saved. seam: `ContentDownloaderPort` fake returning a failed future. | `ContentDownloadFailedEvent` is published and a FAILED Content is saved per RQ-058, and `updateLink` is never called with a metadata value — Link fields stay null. |
| `T-O3-1` | `RQ-030`, `RQ-UOAL-001` | Compare the 201 response with the completion-time write-back, then call `refreshContent`. seam: fakes as in `T-O2-1` plus the `NewLinkUseCase` fake from `T-O1-1`. | 201 is answered before extraction; the write-back runs on the completion continuation after content is saved; `refreshContent` never calls `updateLink` for title/description. |
| `T-O3-2` | `RQ-UOAL-001`, `RQ-063` | Render a list card, a graph label and a QA source for a link with stored extracted values. seam: `none`. | Each surface reads the same stored fields under its baseline rule and baseline JSON shape: list cards render `title`/`description` verbatim with no fallback selector, while graph labels and QA sources keep their `title`-or-URL fallback rule — only the stored values differ from URL copies. |
| `T-O3-3` | `RQ-UOAL-003` | Observe store actions after a successful add. seam: MSW handler as in `T-O1-3`. | `fetchLinks` is not called by `addLink`; the list is not refreshed until reload, and the RQ-563 navigation still runs. |
| `T-C1-1` | `RQ-UOAL-001`, `RQ-UOAL-003` | Trace the write-back and form paths. seam: `none`. | No new HTTP fetch, Ollama/embedding call, service, dependency or schema object is introduced; the fallback reuses text already held. |
| `T-C2-1` | `RQ-UOAL-001`, `RQ-030`, `RQ-561`, `RQ-562`, `RQ-UOAL-002`, `RQ-UOAL-003` | Run the three named test kinds. seam: `none`. | The Javalin endpoint test, focused write-back test and RTL+MSW form test exist and each changed production file that has runtime lines has a covering test; `webapp/src/domain/models/Link.ts` is a type-only `CreateLinkDTO` narrowing with no runtime lines, so its contract is gated by `T-O1-3`'s request-body assertion rather than a coverage line. |
