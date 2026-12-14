---
name: cream-viewmodel
description: How to create a ViewModel in the CREAM project. Use this skill whenever the user asks to add a ViewModel, wire up a screen, or create any state holder that needs a dependency from DataContainer. The pattern is manual DI via a companion object factory — no Hilt, no Koin.
---

# CREAM ViewModel Pattern

## The pattern

1. Every ViewModel extends `BaseViewModel<C, S, E>` (`ui/viewmodel/BaseViewModel.kt`): `C` is its screen container, `S` its `UiState`, `E` its `<Screen>Event` sealed interface (empty, `sealed interface MyEvent`, if the screen has no events). The base holds `uiState` and `events`; the ViewModel never declares its own backing fields. It changes state with `updateUiState { it.copy(...) }` and sends events with `sendEvent(event)`.
2. Every screen has a `<Screen>Container` in its package, even if it's empty. It holds the screen's consumer-scoped dependencies (transformers, formatters, anything stateless or owned by this screen alone) and its runtime arguments (nav args), never repositories. Dependencies are constructor parameters that default to the real instance; runtime arguments are constructor parameters with no default.
3. The ViewModel takes repositories and its container as constructor parameters, passes `container` and `initialUiState` to `BaseViewModel`, and reads consumer-scoped dependencies as `container.uiTransformer`.
4. A `companion object` owns a `factory(dataContainer: DataContainer)` function (plus any runtime arguments) that builds the screen container, then the ViewModel from the repositories on `DataContainer` and the container, and returns a `ViewModelProvider.Factory`. The screen container lives as long as the ViewModel.
5. At the call site, `LocalDataContainer.current` provides the container — no threading of dependencies through composable params.

## Template

```kotlin
/**
 * The consumer-scoped dependencies of the My screen.
 *
 * @property uiTransformer Converts my domain models into what the screen shows.
 */
class MyContainer(
    val uiTransformer: MyUiTransformer = MyUiTransformer(),
)
```

A screen with no consumer-scoped dependencies or runtime arguments still gets one, empty: `class MyContainer`.

```kotlin
class MyViewModel(
    container: MyContainer,
    private val myRepository: MyRepository,
) : BaseViewModel<MyContainer, MyUiState, MyEvent>(
    container = container,
    initialUiState = MyUiState(),
) {

    // init, behavior; reads container.uiTransformer, calls updateUiState / sendEvent

    companion object {
        fun factory(
            dataContainer: DataContainer,
        ) =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(
                    modelClass: Class<T>,
                ): T {
                    val container = MyContainer()
                    return MyViewModel(
                        container = container,
                        myRepository = dataContainer.myRepository,
                    ) as T
                }
            }
    }
}
```

`container` is a plain constructor parameter, not a `val`: `BaseViewModel` holds it as a `protected` property. When the initial state depends on a dependency, compute it in the super call, e.g. `initialUiState = MyUiState(profile = container.uiTransformer.toProfile(authRepository.currentUser))`.

## Call site (inside a composable)

```kotlin
val dataContainer = LocalDataContainer.current
val myViewModel: MyViewModel = viewModel(
    factory = MyViewModel.factory(dataContainer)
)
```

## Wiring a new repository into DataContainer

If the ViewModel needs a repository that doesn't exist yet:

1. If it needs a new datasource, add the interface and an impl with an `internal constructor` to `:remote-datasource` or `:local-datasource` (`<module>/.../<feature>/`). Expose it as a property on the module's container (`RemoteDataSourceContainer` / `LocalDataSourceContainer`), built in the container impl.
2. Add the repository interface and impl to `:data` (`data/.../repository/<feature>/`). The impl takes datasource interfaces in its constructor.
3. Add the repository as a property on `DataContainer` (`data/.../di/DataContainer.kt`), typed as the interface and built from the module containers' datasources.

See "Dependency injection" in [docs/architecture.md](../../../docs/architecture.md).

## Key rules

- Repositories go in the ViewModel constructor — never fetched ad hoc inside the VM.
- The companion `factory` always takes `DataContainer`, not individual repositories. This keeps call sites uniform and means the VM owns the knowledge of which dependency it needs.
- `LocalDataContainer` is provided once at the root in `MainActivity` — never re-provided lower in the tree.
- No Hilt, no Koin, no service locator pattern elsewhere.
- `UiState` describes what the screen shows. See "UI state" in STYLE.md.
- Composables own their input types (`ProfileSection` takes `ProfileSectionData`, declared in `components/ProfileSection.kt`). The VM never defines a component's shape and never formats. See "Composable data" in STYLE.md.
- Every domain → UI conversion goes through the screen's `<Screen>UiTransformer`, which the screen container constructs and the VM reads as `container.uiTransformer`. VM tests mock it and pass `<Screen>Container(uiTransformer = mockTransformer)`; `<Screen>UiTransformerTest` tests it. See "UI transformers" in STYLE.md.
- One-time instructions to the screen go on the `events` flow `BaseViewModel` exposes, sent with `sendEvent`, not in `UiState`. See "Events" in STYLE.md.
- Dependencies that don't come from `DataContainer` are consumer-scoped: construct them in the screen container, as constructor-parameter defaults, and read them from the container the VM takes.
- A screen container never holds a repository or anything app-scoped. Those come from `DataContainer`.
