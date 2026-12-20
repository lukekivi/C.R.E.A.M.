# STYLE

Code conventions for the CREAM codebase. All contributors (human and AI) follow these.

## Documentation

Every Kotlin declaration gets a KDoc comment — class, interface, object, function (member, extension, top-level), property, and parameter. This includes trivial-looking helpers and one-liners.

Exceptions:
- Local declarations inside a function body.
- Test sources. Test classes and tests don't get KDoc. Test helpers may have KDoc when it explains what the helper stands in for or verifies; they don't need it.
- Companion objects. Their members are documented instead.
- `override` members — they inherit KDoc from the supertype declaration. Only add KDoc on an override if its behavior diverges from the parent contract in a way the caller needs to know.

KDoc is always **multiline**, even for one-sentence comments. Never use the single-line `/** ... */` form anywhere; where a multiline KDoc isn't wanted, a `//` comment is fine.

```kotlin
/**
 * Signs the current user out.
 */
fun signOut()
```

### Parameters

Every parameter on a function, constructor, or class declaration is documented with an `@param` tag in the enclosing KDoc — including for primary-constructor parameters that double as properties. If a function has zero parameters, no `@param` tags are written.

```kotlin
/**
 * Signs in with [email] and [password], returning a [NetworkResult] wrapping the signed-in [User].
 *
 * @param email Email address of an existing account.
 * @param password Password for that account.
 */
suspend fun signInWithEmail(
    email: String,
    password: String,
): NetworkResult<User>
```

`@return` is optional — only add it when the return value carries meaning that isn't obvious from the function description and signature.

### Properties

Every property declared at the top level, in a class, interface, or object — `val`, `var`, computed, or backing — gets its own KDoc directly above it.

```kotlin
/**
 * The currently signed-in user, or null if no session is active.
 */
val currentUser: User?
```

Properties promoted from primary-constructor parameters (`class Foo(val bar: Bar)`) are documented via `@param`/`@property` on the class KDoc rather than a separate KDoc on the parameter.

### Backing properties

When a class exposes an immutable view of a mutable property, name the mutable holder `mutableX` and the public view `x`. Do not use the underscore-prefix idiom (`_x`).

```kotlin
private val mutableItems = MutableStateFlow(emptyList<Item>())
val items: StateFlow<List<Item>> = mutableItems.asStateFlow()
```

ViewModels inherit their UI state and events backing properties from `BaseViewModel` and don't declare their own.

### Contract, not implementation

KDoc describes the **contract**, meaning what a caller can rely on. It does not describe the implementation. Run each KDoc sentence through these tests as you write it. If a sentence fails one, delete or rewrite it:

1. **Rewrite test.** Suppose the body were rewritten with the same behavior. If the sentence would have to change, it describes the implementation.
2. **Caller test.** A caller sees the signature and nothing else. Mention only what a caller can observe or must know: inputs, the result, side effects, failures, threading.
3. **No narration.** Don't walk through the body step by step. Watch for "first", "then", "for each", "followed by", "calls", "until it ends". Name what comes out, not how it is built.
4. **No outsiders.** Don't name collaborators, private members, or other types' state that aren't in the signature. If the reader needs them, link the type with `[Type]` and let its own KDoc explain.
5. **One job.** Describe what this declaration does. Don't describe what happens elsewhere because of it.

Bad: leaks the backing tech, which can change without breaking the contract:
```kotlin
/**
 * Signs in by calling FirebaseAuth.signInWithEmailAndPassword and awaiting the Task.
 */
suspend fun signInWithEmail(...)
```

Good: describes behavior the caller cares about:
```kotlin
/**
 * Signs in with [email] and [password]. Returns a failure if the credentials are rejected
 * or the network is unavailable.
 */
suspend fun signInWithEmail(...)
```

For `private` declarations, still prefer behavior-first phrasing. Only mention implementation details when a maintainer would otherwise be misled — e.g. a non-obvious invariant, a workaround for a specific bug, or a subtle ordering requirement. If you can delete the impl-detail sentence without making the code harder to maintain, delete it.

**Vendor names in KDoc.** Don't name a vendor or backing technology (Plaid, Firebase, Room, Retrofit…) in KDoc for types that are meant to be vendor-neutral — e.g. domain models in `:core`. For tightly-coupled classes the coupling is explicit and intentional, so naming the vendor is fine.

## Function and constructor parameters

When a function, constructor, or class declaration has any parameters, put each on its own line with a trailing comma, even when there is only one. The closing paren (and return type, if any) goes on its own line.

```kotlin
fun signInWithEmail(
    email: String,
    password: String,
): NetworkResult<User>

fun observeTransactions(
    accountId: String,
): Flow<List<Transaction>>
```

This applies to interfaces, abstract declarations, overrides, concrete implementations, and data classes alike. Adding or removing a parameter then touches only its own line. Lambdas and function types are exempt.

### Call arguments

In main code, a call with two or more arguments puts each argument on its own line with a trailing comma. The closing paren goes on its own line. This includes composables, `Modifier` calls, effect keys, and build scripts. Calls with one argument stay on one line. Tests are exempt.

```kotlin
Icon(
    imageVector = Icons.Default.Add,
    contentDescription = "Link an institution",
)
authRepository
    .signInWithEmail(
        email = email,
        password = password,
    )
```

A call with two or more arguments names every one of them, in main code and tests, so reordering a declaration's parameters can't silently swap them. Varargs, `remember` and effect keys, and Java methods, which can't take names, are exempt. Named arguments follow the declaration's order, except that `modifier` stays last.

`copy(...)` goes further, in tests too: every argument is named and on its own line, even when there is only one. An argument that takes more than a name or property access (an elvis, a call, a string template) goes in a local `val` first.

```kotlin
val errorMessage = cause.message ?: SIGN_IN_FAILED_MESSAGE
updateUiState {
    it.copy(
        isLoading = false,
        errorMessage = errorMessage,
    )
}
```

### Multi-line arguments

When an argument expression at a call site spans more than one line, extract it into a local `val` first and pass the `val`.

```kotlin
val request = mapOf(
    "itemId" to itemId,
    "cursor" to cursor,
)
val response = functions
    .getHttpsCallable(SYNC_TRANSACTIONS)
    .call(request)
```

### Modifier argument

At a composable call site, `modifier` is always the last argument, before any trailing lambda. Modifier chains often span several lines; keeping them last means a call always breaks at its end rather than partway through. A `modifier` chain is exempt from "Multi-line arguments": it stays inline.

```kotlin
Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
) {
    ...
}
```

## Expression-body functions

When a function uses `=` to specify an expression body, place the body expression on a new line, indented under the function header. Do not write `=` and the body on the same line.

```kotlin
fun <T : ViewModel> create(
    modelClass: Class<T>,
): T =
    LoginViewModel(dataContainer.authRepository) as T
```

This minimizes diff churn if the body later needs to grow into a block body — only the header line changes (`=` → `{`) and a closing `}` is added; the body line stays put.

## When branches

When a `when` branch's body spans more than one line, wrap it in curly braces. Single-line branches stay bare. A branch with several conditions puts each condition on its own line.

```kotlin
when (state) {
    Status.Idle,
    Status.Loading -> Unit
    is Status.Failed -> {
        logger.log(state.cause)
        retryCount++
    }
}
```

## Method chains

When chaining two or more method calls (`.foo().bar()`), put the receiver alone on the first line, then each call on its own line, indented one level deeper. A constructor call such as `Foo.Builder()` counts as the receiver.

```kotlin
authRepository
    .signInWithEmail(email, password)
    .onSuccess { handleSignedIn() }
    .onFailure(::handleFailure)
```

Single-call chains (`foo.bar()`) stay on one line. Builder-style chains follow the same rule:

```kotlin
GetGoogleIdOption.Builder()
    .setFilterByAuthorizedAccounts(false)
    .setServerClientId(serverClientId)
    .build()
```

## Returns

A function has at most one `return`, at the end. Don't return early, including `?: return` and labeled returns such as `return@LaunchedEffect`; branch with `if`/`when` instead. Several exit points make a function harder to follow.

## Extension receivers

Inside an extension function, reference the receiver's members with an explicit `this` (`this.error`, `this.toResult()`), so it's clear which values come from the receiver. Class members don't take `this`.

## ViewModel formatting

Every ViewModel extends `BaseViewModel` and takes its screen container. The primary constructor and the super call both use the per-line / trailing-comma format above:

```kotlin
class FooViewModel(
    container: FooContainer,
    private val someRepository: SomeRepository,
) : BaseViewModel<FooContainer, FooUiState, FooEvent>(
    container = container,
    initialUiState = FooUiState(),
) {
```

The `UiState` type is defined **below** the ViewModel class, not above. The ViewModel is the primary declaration; UiState is a supporting type.

## UI state

A screen's UI state is owned by a data class defined in its ViewModel. These data classes come in 
the form of `<FeatureName>UiState`. It declares how the screen should look right now. Screen 
component data that depends on business logic should all come from this.

### Who defines it?
Each screen has one `UiState`, defined in the same file as its ViewModel, but composed of 
[data classes](#composable-data) and other basic state. 

`BaseViewModel` holds it and exposes it read-only as `uiState: StateFlow<FooUiState>`. Only the
ViewModel changes it, and it changes it via `updateUiState { it.copy(...) }`.

#### Composable data

A composable that takes structured data takes one `data: <Name>Data` parameter, named after the 
composable: `AccountItem` takes `AccountItemData`. The class is declared in the composable's file,
below the composable.

- `*Data` fields hold display-ready values: formatted strings, flags, ids. A composable never 
 formats, cases, or joins them.
- Never build UI from a domain model.
- A type that feeds a composable lives in that composable's file in the screen's `components`
 subpackage, never in the ViewModel file. The ViewModel file declares only the screen's master
 state: the `UiState` and the sealed type that picks which content the screen shows.

#### Lazy lists

A lazy list is its own composable, `<Screen>List`, in the screen's `components` subpackage. It takes
`items: List<<Screen>ListItem>`, and `<Screen>ListItem` is a sealed interface declared below it in
the same file, with a `key: String`. Each variant is one kind of entry and wraps what its composable
shows (its `*Data`, or a plain value for a one-field composable). The `UiState` holds the list.

- The UI transformer builds the whole list, including headers, separators, and empty-state
 entries. The screen never decides which entries to show: it never checks a list for emptiness,
 groups, or filters.
- `<Screen>List` renders the list with one `items(items, key = { it.key })` call and a `when` that
 maps each variant to its composable.
- The entries' composables live in the list's file, below `<Screen>ListItem`, as `private`
 composables. Each `*Data` stays public, below its composable, since the transformer builds it.

```kotlin
// components/FooList.kt
@Composable
fun FooList(
    items: List<FooListItem>,
) {
    LazyColumn {
        items(
            items = items,
            key = { item -> item.key },
        ) { item ->
            when (item) {
                is FooListItem.Header -> FooHeader(item.title)
                is FooListItem.Row -> FooRow(item.data)
                FooListItem.Empty -> FooEmpty()
            }
        }
    }
}

sealed interface FooListItem {
    val key: String

    data class Header(
        override val key: String,
        val title: String,
    ) : FooListItem

    data class Row(
        val data: FooRowData,
    ) : FooListItem {
        override val key: String = data.id
    }

    data object Empty : FooListItem {
        override val key: String = "empty"
    }
}
```

### Who creates it?

UI state is produced in two ways:
1. From domain state via a [UI transformer](#ui-transformers)
2. Sensible defaults in the `initialUiState` the ViewModel passes to `BaseViewModel`

### Who consumes it?
The screen collects it with `collectAsStateWithLifecycle()` and hands each piece to the composable
that shows it.

### Example
The composable state is defined as follows:
```kotlin
/**
 * ...
 */
@Composable
fun AccountItem(
    data: AccountItemData,
) {
    ...
}

/**
 * What an [AccountItem] shows.
 * ...
 */
data class AccountItemData(
    val accountId: String,
    val balance: String,
    val details: String,
    val name: String,
)
```
And the ViewModel manages it like so:
```kotlin
class FooViewModel(
    container: FooContainer,
    ...,
) : BaseViewModel<FooContainer, FooUiState, FooEvent>(
    container = container,
    initialUiState = FooUiState(),
) {
    fun refresh() {
        updateUiState {
            it.copy(
                isRefreshing = true,
            )
        }
        ...
    }
}

data class FooUiState(
    val header: FooHeaderData = FooHeaderData.Empty,
    val isRefreshing: Boolean = false,
    val items: List<FooItemData> = emptyList(),
)
```

## Events

A one-time instruction from a ViewModel to its screen (open an external flow, show a toast, navigate) is an event, not state. Events go on the `events` flow `BaseViewModel` exposes, never in the `UiState`. The ViewModel names its event type as `BaseViewModel`'s third type argument, a `<Screen>Event` sealed interface that stays empty if the screen has no events, and sends with `sendEvent(event)`. The screen handles them with `EventsEffect`.

```kotlin
class FooViewModel(
    ...
) : BaseViewModel<FooContainer, FooUiState, FooEvent>(
    ...
) {
    private fun handleLinkToken(
        linkToken: String,
    ) {
        val event = FooEvent.OpenLink(linkToken)
        sendEvent(event)
    }
}

sealed interface FooEvent {
    data class OpenLink(
        val linkToken: String,
    ) : FooEvent
}
```

```kotlin
EventsEffect(viewModel.events) { event ->
    when (event) {
        is FooEvent.OpenLink -> {
            linkLauncher.launch(event.linkToken)
        }
    }
}
```

## Packages

- A feature package holds behavior: interfaces, implementations, factories, composables.
- Data types it exposes (data classes, enums, sealed types) go in its `model` subpackage.
- A screen's `UiState` stays in the screen package, next to its ViewModel.
- A screen's composables, other than the screen composable itself, go in its `components` subpackage.
- A composable's `*Data` type stays in the composable's file.
- A screen's UI transformer stays in the screen package.

## Coroutines

Inject `CreamDispatchers` rather than referencing `Dispatchers` directly. See
[docs/architecture.md](docs/architecture.md#coroutines).

## Visibility

Make a member `private` unless code outside its class uses it, or a framework needs it visible.
Tests don't count: test a class through what its callers use, not through helpers made public for
the test.

## Declaration order

Order declarations alphabetically unless a more natural order adds value. This covers a file's
top-level declarations, class members, constructor parameters, data class properties, sealed
subtypes, enum entries, and tests.

- **Class members** go in groups: properties, `init` blocks, secondary constructors, functions,
 nested types, then the companion object (see [Companion objects](#companion-objects)).
 Alphabetize within each group.
- **Test classes** go: properties, lifecycle hooks (`@BeforeEach`, then `@AfterEach`), tests and
 `@Nested` classes together, helpers, then the companion object.
- **A file** starts with its primary declaration, the one the file is named for. The rest are
 alphabetized, except that a supporting type sits directly below what it supports: the `UiState`
 (and any event type) below its ViewModel, a `*Data` below its composable, `<Screen>ListItem`
 below its list.

Some natural orders that win over alphabetical:

- Initialization order. A property whose initializer uses another property goes below it, and a
 backing `mutableX` sits directly above `x`.
- Statements, `when` branches, Setup / Test / Verify sections, and `verify { }` blocks, which follow
 the order things happen.

## Companion objects

Companion objects are declared at the end of the class body, after all other members.

## Constants

These rules cover non-UI constants for now.

- Declare constants as `const val` named in `SCREAMING_SNAKE_CASE`.
- A class's constants go in its companion object, not at the top level of the file, so they sit at the end of the class.
- A file with no class keeps its constants at the bottom of the file.
- Keep a constant `private` unless code outside its class uses it.

## Tests

Group a test class's tests by the method under test, each group in a JUnit 5 `@Nested inner class` named after that method. Test names then describe only the behavior. Don't use `// region` comments.

```kotlin
class InstitutionTransformerTest {

    @Nested
    inner class ToLinkToken {

        @Test
        fun `returns the link token`() {
            ...
        }
    }
}
```

### Setup / Test / Verify

Split every test body into `// Setup`, `// Test`, and `// Verify` sections, separated by a blank line, so a reviewer can see at a glance what is arranged, what is exercised, and what is checked. Leave out any section that would be empty.

- **Setup**: fixtures, mocks, stubs, and expected values. Any expected value that involves construction (e.g. `NetworkResult.Success("lt-abc")`, `listOf(domain)`, `LocalDate.of(...)`) goes in an `expected` val (or `expected<Thing>` when there are several) rather than inline in an assertion.
- **Test**: the call(s) under test. Capture results in a `val` instead of calling inside an assertion.
- **Verify**: assertions and `verify`/`coVerify` calls.

A constructed value used in more than one place in a test (e.g. passed to the call under test and checked in a `verify`) goes in a `val` in Setup, or is read back from the fixture that already holds it (e.g. `delta.removedIds`).

When the assertion itself runs the call (e.g. `assertThrows`), there is no separate Test section; the test only gets a `// Verify` section.

### Confirm verified

A test class with mocked collaborators calls `confirmVerified(...)` on all of them once, in its top-level `@AfterEach` `tearDown`, so any call a test didn't explicitly verify fails that test. Tests don't call it themselves. This means each test verifies every call it causes, including calls to stubbed methods. A `confirmVerified` call always puts each mock on its own line with a trailing comma, and the closing paren on its own line, even though tests are otherwise exempt from the call-argument rule.

- "Collaborators" are the mocks injected into the class under test, plus mocks that model a call the class makes across a boundary (e.g. a callable reference). Mocks that only stand in for data values, and mocks of library internals (e.g. a Firebase `Task`), are left out.
- A collaborator mock that a test creates itself (e.g. a callable returned by a setup helper) is out of `tearDown`'s reach, so that test confirms it at the end of its Verify section.
- Verify non-suspend calls in one `verify { }` block and suspend calls in one `coVerify { }` block, each listed in the order they happen. A `coVerify` block holds only suspend calls. Only split further when the verification parameters differ, e.g. `coVerify(exactly = 0) { }` for calls that must not happen.

```kotlin
class InstitutionRemoteDataSourceImplTest {

    private val functions: FirebaseFunctions = mockk()
    private val transformer: InstitutionTransformer = mockk()

    @AfterEach
    fun tearDown() {
        confirmVerified(
            functions,
            transformer,
        )
    }

    @Nested
    inner class CreateLinkToken {

        @Test
        fun `returns the transformed link token`() = runTest {
            // Setup
            val callable = setupCallable(CREATE_LINK_TOKEN, response)
            every { transformer.toLinkToken(response) } returns "lt-abc"
            val expected = NetworkResult.Success("lt-abc")

            // Test
            val result = dataSource.createLinkToken()

            // Verify
            assertEquals(expected, result)
            verify {
                functions.getHttpsCallable(CREATE_LINK_TOKEN)
                callable.call()
                transformer.toLinkToken(response)
            }
            confirmVerified(
                callable,
            )
        }
    }
}
```

## Module / layer boundaries

A datasource module's only public entry point is its container: an interface with a property per datasource, and a factory function that builds it. Consumers use the container's properties; they never import an impl class.

```kotlin
// in :remote-datasource
interface RemoteDataSourceContainer {
    val auth: AuthDataSource
    val institution: InstitutionRemoteDataSource
}

fun remoteDataSourceContainer(): RemoteDataSourceContainer =
    RemoteDataSourceContainerImpl()
```

Impls have an `internal constructor` and are built only in the module's container impl. `DataContainer` in `:data` builds each module's container once. `:app` depends only on `:data`. See [docs/architecture.md](docs/architecture.md).

## Transformers

Datasource impls, repository impls, and screens keep their conversions in transformers, as the subsections below describe. Elsewhere, a conversion that nothing needs to mock can be a `private` or `internal` extension function in the file that uses it.

### Datasource transformers

When a datasource impl converts raw payloads (callable responses, API bodies) into models, that conversion lives in a `<Feature>Transformer` class in the same package, e.g. `InstitutionTransformer`. Keeping it out of the impl makes the mapping testable and lets impl tests mock it.

- The transformer is an `internal` class injected through the impl's constructor; the module's container passes the real one.
- Impl tests mock the transformer. They verify what is sent to the backend, that the response is handed to the transformer, and that the transformer's result (or failure) is returned.
- Helpers that aren't specific to one feature, such as casts, go in a neutral extensions file in the module (e.g. `com.lucaskivi.cream.remote.CastExtensions`), not in the transformer.

### Repository transformers

When a repository impl converts state it doesn't own (datasource results and models) into state it owns (domain models, the state it exposes), that conversion lives in a `<Feature>RepositoryTransformer` class in the repository's package, e.g. `AuthRepositoryTransformer`.

- A conversion that takes any state the repository doesn't own goes in the transformer, even when it combines that with state the repository owns. The repository resolves its own state into public values (e.g. an item's `TransactionSyncState`) before handing it over, so the transformer never sees private types.
- A conversion whose inputs are all the repository's own state (private types, its in-memory state, or values it has already built) stays a `private` extension in the impl.
- The transformer is an `internal` class. The impl takes it through an `internal constructor`, and `DataContainer` passes a fresh one.
- Methods are named `to<Target>`: `toUser(user)`, `toTransactionsWithSyncState(transactions, syncState)`.

#### Testing
`<Feature>RepositoryTransformerTest` covers the mapping. Impl tests mock the transformer, confirm it in `tearDown`, verify that datasource results (and resolved own state) are handed to it, and check that its results are returned or exposed.

### UI transformers

UI transformers manage transforming ViewModel internal state into external state that is consumed by
the UI. They are named like `<Screen>UiTransformer`, e.g. `InstitutionsUiTransformer`. They cover 
composable `*Data` and any `UiState` value derived from a domain model. A screen that shows nothing
derived from a domain model has no UI transformer.

- The transformer is a class in the screen package. The screen's `<Screen>Container` constructs it, passing its own dependencies (e.g. `CurrencyFormatter`), as a constructor-parameter default. The ViewModel reads it as `container.uiTransformer`.
- Methods are named `to<Target>`: `toAccountItemData(account)`, `toConfirmDisconnect(institution)`.
- The respective ViewModel is the only thing that ever calls the transformer.

#### Testing
`<Screen>UiTransformerTest` covers the mapping and formatting. ViewModel tests mock the transformer,
pass it in with `<Screen>Container(uiTransformer = uiTransformer)`, and verify that domain models are
handed to it and its results land in the `UiState`.
