# Architecture

How CREAM is layered, how its modules depend on each other, and how objects get their dependencies.

## Layers

Data flows up: Datasource → Data → UI.

## Modules

```mermaid
flowchart TD
    app[":app<br/>UI layer"]
    data[":data<br/>Data layer"]
    remote[":remote-datasource<br/>Datasource layer: network"]
    local[":local-datasource<br/>Datasource layer: storage"]
    core[":core<br/>Shared primitives and models"]

    app -->|implementation| data
    data -->|implementation| remote
    data -->|implementation| local
    data -->|api| core
    remote -->|api| core
    local -->|api| core
```

## Dependency injection

Dependencies are wired by hand: there is no DI framework. Fragments are gone and so is Hilt.

Objects are constructed via [containers](#containers). Objects are scoped within their containers.
The top-level container is scoped to the application.

### Containers

The dependency graph is built by a tree of containers:

| Container | Module | Built by | Holds                                                                                              |
|---|---|---|----------------------------------------------------------------------------------------------------|
| `DataContainer` | `:data` | `CreamApplication.onCreate()` | Each datasource module's container and the repositories.                                           |
| `RemoteDataSourceContainer` | `:remote-datasource` | `DataContainer`, via `remoteDataSourceContainer()` | Remote datasources, and the network clients they share.                                            |
| `LocalDataSourceContainer` | `:local-datasource` | `DataContainer`, via `localDataSourceContainer(context)` | Local datasources, and the database they share.                                                    |
| `<Screen>Container` | `:app` | The screen's ViewModel factory | The screen's consumer-scoped dependencies, such as its UI transformer, and its runtime arguments. Every ViewModel has one, even if empty, and takes it directly. |

App-scope containers are named for the layer they build (`DataContainer`,
`RemoteDataSourceContainer`, `LocalDataSourceContainer`). Screen containers are named for their
screen (`<Screen>Container`) and hold only consumer-scoped dependencies and runtime arguments.

A datasource module exposes exactly one public entry point: its container interface and the factory
function that builds it. Datasource impls have `internal` constructors and are built only inside the
module's container impl. `:data` can't build a datasource any other way.

Repositories are built directly in `DataContainer`. They live in `:data` alongside it, so nothing
crosses a module boundary and no factory is needed. Nothing outside `:data` constructs a repository
impl.

A repository may depend on another repository, through its interface; see
[ADR 0004](decisions/0004-repositories-may-depend-on-repositories.md). Work that must run once when
the app starts belongs to `ColdStartRepository`, which `CreamApplication.onCreate()`
starts right after building `DataContainer`.

ViewModels need a factory for a different reason: Android constructs them, so a
`ViewModelProvider.Factory` is the only way to pass constructor arguments.

The UI reaches `DataContainer` through composition. `MainActivity` reads it from the `Application`
and provides it through `LocalDataContainer`, once, at the root of the tree. Composables read
`LocalDataContainer.current` and pass it to a ViewModel factory. Nothing else touches the
`Application`, and no composable takes the container or a repository as a parameter.

### Getting a dependency

Dependencies are constructor injected. Where the dependencies come from, depends on the dependency's
scope. Whoever owns that scope provides the dependency. There are two scopes in the app:
- App scope
- Consumer scope

#### App scope
A dependency should be app scoped if it holds state or a resource that must be single. Examples: a
database connection, a network client, an in-memory cache, a stream several screens observe. Two
instances would disagree or waste the resource. Shared dependencies are built once, as a container
property.

App scope properties live as long as the `Application` does, and they are provided to ViewModels
via the `DataContainer`.

#### Consumer scope
A dependency should be consumer scoped if it is stateless, or its state belongs to one consumer.
Examples: transformers, formatters, mappers. Whoever builds the consumer builds a fresh instance,
which lives as long as the consumer.

Consumer scope properties are provided to ViewModels via their own tightly coupled containers.
Each ViewModel takes its screen container as a constructor parameter and reads them from it. A
container's dependencies are constructor parameters that default to the real instance, so the
factory builds it with no arguments and a ViewModel test passes mocks instead.

### Runtime dependencies
To give a ViewModel a runtime parameter, such as a nav argument, the factory takes it alongside
the `dataContainer` and passes it to the screen container's constructor. The ViewModel reads it
from the container, as do any consumer-scoped dependencies that need it.

```kotlin
fun factory(
    dataContainer: DataContainer,
    accountId: String,
): ViewModelProvider.Factory {
    ...
    val container = AccountDetailContainer(accountId = accountId)
    ...
}
```

### Finding a dependency

The code is the graph. To find where a dependency comes from, follow constructors up: the class's
constructor, then the container that calls it. Containers are the only places objects are built, so
the trail always ends in a container. To see everything shared at app scope, read
`DataContainer` and the two datasource module containers it builds. Together they're the whole
app-scope graph.

### Adding a dependency

1. **Check the containers first.** If what you need is already a container property, use it. Don't
 build a second one.
2. Add it to the constructor of the class that uses it.
3. Decide its scope.
4. **Shared datasource:** add a property to the module's container interface, and build the impl in
 the container impl. A client it shares with other datasources goes in a private property of the
 container impl, or at file level if it's process-wide.
5. **Shared repository:** add an interface-typed property to `DataContainer`, passing it datasources
 from the module containers.
6. **Consumer owned:** add it to the screen's `<Screen>Container` as a constructor parameter that
 defaults to the real instance.

## Coroutines

Inject `CreamDispatchers` (in `:core`) instead of referencing `Dispatchers`; tests pass test
dispatchers.
