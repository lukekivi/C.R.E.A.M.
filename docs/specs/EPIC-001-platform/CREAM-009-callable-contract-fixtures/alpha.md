## 🤖 kivi-sdlc · Campaign Alpha

**Stage:** recon ✓ · plan ✓ · work ✓ · **PR:** https://github.com/lukekivi/C.R.E.A.M./pull/28

**Summary:** Shipped in PR #28. `contracts/` holds one response fixture per callable. `functions/` gained vitest (`npm test`): it runs each real `onCall` handler with Plaid and Firestore mocked and checks that the JSON-round-tripped output has exactly the fixture's key paths. It also checks that exports and fixtures form the same set, and that nullable keys are still sent when Plaid omits the field. `InstitutionTransformerTest` builds every response from those fixtures, which it loads off the test classpath. No production code changed.

<details><summary>Recon</summary>

**Acceptance criteria**

- One JSON fixture per callable response (`createLinkToken`, `exchangePublicToken`, `listInstitutions`, `syncTransactions`, `disconnectInstitution`) lives in a directory readable by both Gradle and the `functions/` TS tests (e.g. top-level `contracts/`).
- Fixtures are caller-agnostic: they describe each callable's output, populated so every key (including nested ones: `institutions[].accounts[].balance`, `added[]`/`modified[]` transactions, `removed[]` entries) is present.
- `functions/package.json` has an `npm test` script backed by a test runner; `cd functions && npm test` passes.
- For each of the five callables, a server test asserts the callable's output shaping produces exactly the fixture's key set (no missing, no extra keys), at every nesting level.
- Renaming a key in a callable's output shaping (e.g. `transactionId` → `id` in `syncTransactions`'s `shape()`) without updating the fixture fails `npm test`.
- `InstitutionTransformerTest` builds its response payloads from the shared fixtures, not inline maps; `./gradlew :remote-datasource:test` passes.
- Renaming a key in a fixture without updating `InstitutionTransformer` fails `:remote-datasource:test`.
- `npm run build` in `functions/` still succeeds (test files/fixtures don't break `tsc`'s `rootDir: src` build or the deployed bundle).
- No schema/codegen (OpenAPI/protobuf) and no CI changes (out of scope per spec).

**Reconnaissance findings**

- `functions/src/syncTransactions.ts` — the only callable with an extracted shaping function (`shape(t: PlaidTransaction): Txn`, not exported); `removed` and `cursor` assembled inline in the handler. Output types `Txn`/`Output` are local interfaces.
- `functions/src/listInstitutions.ts` — `AccountView`/`InstitutionView` shaping is inline inside the `onCall` handler (Plaid `accountsGet` + Firestore doc), no standalone function.
- `functions/src/createLinkToken.ts`, `exchangePublicToken.ts`, `disconnectInstitution.ts` — outputs are inline object literals: `{linkToken}`, `{itemId, institutionName}`, `{ok: true}`.
- So 4 of 5 callables have no testable shaping seam today; how the server test reaches them (extract shaping, or drive handlers with Plaid/Firestore mocked) is a `/plan` call.
- `functions/package.json` — no test script, no test runner dependency; scripts are build/serve/deploy/logs. `functions/tsconfig.json` has `rootDir: src`, `include: src/**/*.ts`, `resolveJsonModule: true`.
- `functions/README.md:223` — states an automated `npm test` harness is not included; will be stale once this lands.
- `remote-datasource/src/main/java/com/lucaskivi/cream/institution/InstitutionTransformer.kt` — client parser; consumes `linkToken`, `itemId`/`institutionName`, `institutions[]` (+ accounts/balance), sync `added`/`modified`/`removed`/`cursor`. Does not parse `disconnectInstitution` (Impl discards the response).
- `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionTransformerTest.kt` (343 lines) — all payloads inline `mapOf`; includes variant tests (null optional fields, case-insensitive/unknown account type, absent nullable transaction fields, empty lists).
- `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionRemoteDataSourceImplTest.kt` — mocks the transformer; its `mapOf` responses are opaque pass-throughs. Out of scope per spec.
- `remote-datasource/build.gradle.kts` — JUnit 5 + MockK; no test resources or extra source sets configured. No `contracts/` dir exists yet.
- Commit `35d3f1f` (Parse transaction ids from the server's transactionId key) — the CREAM-002 bug this ticket guards against; motivating regression.
- Recent commits on these paths: `10faaed`, `a1238b0`, `22816e6`, `088609a` (style/behavior, not contract-related).

**Clarifications**

- Recon ran under warroom without user access; calls below are conservative defaults for `/plan` to confirm or revisit.
- `disconnectInstitution` gets a fixture and a server-side assertion (spec lists all five), even though the client never parses its response; no client-side fixture use is required for it.
- "Exactly the fixture's keys" is read as key-set equality at every nesting level, not value equality. Whether fixture values must also be type-correct (e.g. nullable fields present as `null` vs. populated) is for `/plan`.
- `InstitutionTransformerTest` variant tests (null fields, odd account types, empty lists) are assumed to start from a fixture and override values, not hand-build new shapes; whether adding/removing keys in variants is allowed is a `/plan` call.
- Spec Out-of-scope excludes CI, so `npm test` is local-only.

</details>

<details><summary>Plan</summary>

**Goal**

Make each callable's response shape one checked-in fixture that both the server's tests and the client's tests read, so a key rename on either side fails a test.

**Approaches considered**

- *Drive the real handlers (chosen).* Call each exported callable's `run(request)`. firebase-functions v2's `CallableFunction.run` is the raw handler (v6.6.0: `func.run = withInit(handler)`). `vi.mock` replaces `src/plaid` and `src/firestore`. No production code changes. Covers inline assembly (`removed`, `cursor`, the `{ok: true}` early return). Cost: more mock setup per callable.
- *Extract pure shaping functions.* Refactor 4 of the 5 callables to export shapers. Inline assembly stays untested unless whole outputs are extracted, and it changes handler code. Rejected, because warroom asked for the smallest seam that leaves handler behavior unchanged.

**Structural decisions**

- **Fixtures:** go in top-level `contracts/`, one file per callable, named `<callable>.json`: `createLinkToken.json`, `exchangePublicToken.json`, `listInstitutions.json`, `syncTransactions.json`, `disconnectInstitution.json`. A short `contracts/README.md` says the fixtures describe each callable's output (not any one client) and states the key-set rule.
  - Every nullable field holds a realistic non-null value.
  - Every array has at least one element: one institution with one account; one each in `added`, `modified` and `removed`.
- **Key-set rule:** `keyPaths(value)`. An object contributes `parent.key` for each key and recurses. An array contributes the union of its elements' paths under `parent[]`. Primitives and `null` contribute nothing.
  - A server test passes when `keyPaths(output)` equals `keyPaths(fixture)`, with nothing missing and nothing extra. Keys only, not values or types.
  - The helper rejects a fixture holding an empty array, so nested keys can't escape the check.
- **Server runner:** vitest `^4`, the newest line that still supports the `engines.node: 20` pin; v5 needs Node 22.12 or later. `functions/package.json` gets `"test": "vitest run"`.
  - Tests live in `functions/test/` (`contracts.test.ts` plus a `keyPaths.ts` helper), outside `src/`, so `tsc` (`rootDir: src`, `include: src/**`) and `lib/` are unaffected.
  - Fixtures load through Vite's JSON import (`../../contracts/<callable>.json`).
  - vitest transpiles the tests without type-checking them. Accepted.
  - firebase.json's deploy ignore list doesn't exclude `functions/test/`, so it will be uploaded. Harmless; left as is.
- **Server test shape:** one test per callable, each calling `<callable>.run({auth: {uid}, data})`.
  - The fake Plaid client implements `linkTokenCreate`, `itemPublicTokenExchange`, `accountsGet`, `transactionsSync` and `itemRemove`, with every optional Plaid field populated.
  - `transactionsSync` returns one page (`has_more: false`) with one added, one modified and one removed entry; the removed entry has a `transaction_id`.
  - The fake Firestore `itemRef` returns `{get, set, delete}` with a populated `ItemDoc`. The fake `itemsCollection().get()` returns one doc.
  - `disconnectInstitution` goes through the Plaid-revoke path, not the early return; both return the same shape.
  - Plus a small `keyPaths` sanity test: a missing nested key and an extra key both produce a mismatch.
- **Gradle access:** the `remote-datasource` test source set adds `rootProject.file("contracts")` as a resources dir. That puts fixtures on the classpath and makes Gradle track fixture edits as test inputs.
  - Confirm the exact AGP 9 DSL during /work.
  - Fallback: `testOptions.unitTests.all { systemProperty("contracts.dir", …); inputs.dir(…) }`.
- **Client JSON parsing:** add `org.jetbrains.kotlinx:kotlinx-serialization-json` as `testImplementation` through the version catalog, on a version compatible with Kotlin 2.0.21. Android's `org.json` is a stub in JVM unit tests, and `Json.parseToJsonElement` needs no serialization compiler plugin.
  - A test-only loader in `remote-datasource/src/test` loads `<callable>.json` from the classpath.
  - It converts JsonElement to `Map<String, Any?>`, `List<Any?>`, `String`, `Boolean`, `Long`/`Double` and `null`, which matches what `InstitutionTransformer` already accepts through `Number`/casts.
  - It follows STYLE.md test-helper rules.
- **Client tests:** every `InstitutionTransformerTest` response starts from a fixture.
  - "Maps every field" tests assert the fixture's values.
  - Variant tests (null optionals, account-type casing or unknown types, absent nullable transaction fields, empty buckets, multiple institutions) may change values, including to null, and may change list contents, including emptying or repeating elements. They may not add, remove or rename keys.
  - The deliberate malformed-shape test (`removed` entry lacking `transactionId`) stays inline.
  - `disconnectInstitution` has no client use. `InstitutionRemoteDataSourceImplTest` is unchanged, as the spec says.
- **PHAME:** test-only additions. No layer or boundary changes and no new production modules. `contracts/` is a neutral top-level home that neither the Android modules nor `functions/` owns.

**Implementation tasks**

1. Write the five `contracts/*.json` from the current output types (`functions/src/*.ts` return types, `AccountView`, `InstitutionView`, `Txn`, `Output`) and add `contracts/README.md`.
2. In `functions/`, add the vitest devDependency and the `test` script, then refresh `package-lock.json`. Add `test/keyPaths.ts` and `test/contracts.test.ts` with the mocks above.
3. Replace the stale "Automated test harness … not included" bullet in `functions/README.md`'s Known gaps with a short Tests note: `npm test` runs the contract tests against `contracts/`.
4. Add the kotlinx-serialization-json catalog entry and `testImplementation`, and point the test resources at `contracts/` in `remote-datasource/build.gradle.kts`.
5. Add the test fixture loader and rewrite `InstitutionTransformerTest` to build its responses from fixtures under the variant rule.

**Related code**

- `functions/src/syncTransactions.ts`: `shape()`, inline `removed`/`cursor`, `Txn`/`Output`. This is the CREAM-002 regression site.
- `functions/src/listInstitutions.ts`: inline `AccountView`/`InstitutionView` shaping.
- `functions/src/createLinkToken.ts`, `exchangePublicToken.ts`, `disconnectInstitution.ts`: inline literal outputs.
- `functions/src/plaid.ts` and `functions/src/firestore.ts`: the modules to mock. `firestore.ts` calls `admin.initializeApp()` on import, and `plaid.ts` reads secrets in `getPlaidClient`.
- `functions/package.json`, `functions/tsconfig.json`: scripts and build scope.
- `functions/README.md`: the stale Known gaps line.
- `remote-datasource/build.gradle.kts`, `gradle/libs.versions.toml`: test resources and the JSON dependency.
- `remote-datasource/src/main/java/com/lucaskivi/cream/institution/InstitutionTransformer.kt`: the client parser the fixtures feed.
- `remote-datasource/src/test/java/com/lucaskivi/cream/institution/InstitutionTransformerTest.kt`: the test to migrate.
- `STYLE.md` (Tests): Setup/Test/Verify, `@Nested` per method, test-helper KDoc.

**Validation**

- `cd functions && npm ci && npm test && npm run build`. Tests pass, the build succeeds, and `lib/` holds no test output.
- `./gradlew :remote-datasource:test` passes.
- Mutation checks, each reverted afterwards:
  - Rename `transactionId` in `shape()`: `npm test` fails.
  - Rename a key in `contracts/syncTransactions.json`: both `npm test` and `:remote-datasource:test` fail.
  - Edit a fixture only: Gradle reruns the tests rather than reporting them up to date.
- Style review against STYLE.md.

**Open questions**

None.

</details>

<details><summary>Work notes</summary>

- **Shipped**
  - Branch `test/callable-contract-fixtures`, PR https://github.com/lukekivi/C.R.E.A.M./pull/28.
  - `35ae995` Pin callable responses to shared contract fixtures: `contracts/`, vitest, server tests, `functions/README`.
  - `8b4d187` Build InstitutionTransformerTest from contract fixtures: catalog, `remote-datasource` Gradle, loader, test rewrite, README client lines.
- **Decisions**
  - AGP 9 DSL: `android { sourceSets { getByName("test") { resources.srcDir(rootProject.file("contracts")) } } }` works as-is, so the fallback wasn't needed. Gradle tracks fixture edits: a fixture-only change reran `testDebugUnitTest`, and an unchanged tree reported UP-TO-DATE. `contracts/README.md` also ends up on the test classpath. Harmless.
  - kotlinx-serialization-json is `1.9.0`, not a Kotlin 2.0.21 line. AGP 9's built-in Kotlin resolves stdlib/KGP 2.2.10. The catalog's `kotlin = 2.0.21` only drives the compose plugin.
  - The loader `contractFixture(callable)` sits in the test package `com.lucaskivi.cream.remote` (`ContractFixtures.kt`). It reads the classpath through the context classloader. JSON numbers become `Long` when whole and `Double` otherwise.
  - The Kotlin tests name fixtures through the existing `InstitutionRemoteDataSourceImpl` callable-name constants, so a client callable name that differs from the fixture file name fails too.
  - The variant rule is enforced in code: the private `Map.with(key, value)` helper `require`s that the key already exists.
  - "Maps every field" tests compare whole data-class `expected` values built from fixture literals, not values read back from the fixture. A key rename that the client reads as nullable (`as?`) still fails that way.
  - Fixture ids are short and readable (`item-1`, `acc-1`, `tx-added`, `cursor-1`), not Plaid-looking. They are only examples.
  - npm install used a scratch `--cache` dir because `~/.npm/_cacache` had a permission error. This is environmental and doesn't affect the lockfile. npm also re-hoisted `debug`/`ms` in the lockfile.
- **Deviations from plan** (all additive, all from the test-quality review)
  - Server outputs are JSON round-tripped before `keyPaths`. The wire drops `undefined` keys, so a handler that loses `?? null` would otherwise pass.
  - Two absent-optional cases: Plaid omits `mask`/`subtype`/balances, and Plaid omits `iso_currency_code`/`merchant_name`/`category`. Both pin the rule that nullable keys are sent as `null`, never omitted, and `contracts/README` now says so. Mutation-checked: dropping `?? null` on `merchantName` fails.
  - Coverage guard: `src/index.ts` exports, `contracts/*.json`, and the test's `runs`/`contracts` tables must be equal sets. Mutation-checked with a stray fixture.
  - The server tests are table-driven (`it.each`) instead of five hand-written `it`s.
- **Validation**
  - `npm ci`, `npm test` (13 pass), and `npm run build` all succeed, and `lib/` has no test output.
  - `./gradlew :remote-datasource:test` passes.
  - Mutation checks, each reverted:
    - `transactionId`→`id` in `shape()` fails npm.
    - `merchantName` renamed in the fixture fails both suites.
    - The transformer's `transactionId` key renamed fails Gradle.
    - An extra key in `removed[]` fails npm.
  - The test file type-checks under `tsc --module esnext --moduleResolution bundler`. It is not type-checked in `npm test`; vitest only transpiles, as the plan accepted.
  - Reviews: completeness PASS (its `undefined`-key nit is fixed). Test-quality findings were triaged as above. Style review's named-argument and `@param` findings are fixed.
- **Soft spots**
  - Keys only. A server type change (`amount` becomes a string, `date` becomes an object) passes `npm test` and fails only at Kotlin runtime casts. The plan left types out of scope on purpose.
  - Tests use `import.meta.url`, which is fine under vitest. A future `tsc` pass over `test/` with the build's CJS config would reject it (TS1470).
  - `disconnectInstitution.json` has no client reader, because the client discards the response. The README documents that.
  - The fakes ignore their arguments (Firestore path, Plaid request). That suits shape tests but checks no behavior. The functions README Known gaps says behavior is still checked manually.
  - The `throws when a removed entry lacks transactionId` test stays an inline map, per the plan.
- **Follow-ups**
  - Optional: compare leaf types (string/number/boolean/null) in `keyPaths`.
  - Optional: run `npm test` in CI once CI exists. CI was out of scope.

</details>
