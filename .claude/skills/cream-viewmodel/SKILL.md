---
name: cream-viewmodel
description: How to create a ViewModel in the CREAM project. Use this skill whenever the user asks to add a ViewModel, wire up a screen, or create any state holder that needs a dependency from DataContainer. The pattern is manual DI via a companion object factory — no Hilt, no Koin.
---

# CREAM ViewModel Pattern

## The pattern

1. ViewModel takes repositories as constructor parameters, plus its screen's `<Screen>UiTransformer` when the screen shows anything derived from a domain model.
2. Consumer-scoped dependencies (transformers, formatters, anything stateless or owned by this screen alone) live in a `<Screen>Container` in the screen's package. It holds only those, never repositories.
3. A `companion object` owns a `factory(dataContainer: DataContainer)` function that builds the screen container, then the ViewModel from the repositories on `DataContainer` and the dependencies on the screen container, and returns a `ViewModelProvider.Factory`. The screen container lives as long as the ViewModel.
4. At the call site, `LocalDataContainer.current` provides the container — no threading of dependencies through composable params.

## Template

```kotlin
/**
 * The consumer-scoped dependencies of the My screen. Built by [MyViewModel.factory], so it lives
 * as long as the [MyViewModel] it builds.
 */
class MyContainer {
    /**
     * Converts my domain models into what the screen shows.
     */
    val uiTransformer = MyUiTransformer()
}
```

```kotlin
class MyViewModel(
    private val myRepository: MyRepository,
    private val uiTransformer: MyUiTransformer,
) : ViewModel() {

    // state, flows, etc.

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
                        myRepository = dataContainer.myRepository,
                        uiTransformer = container.uiTransformer,
                    ) as T
                }
            }
    }
}
```

A screen with no consumer-scoped dependencies has no container; its factory builds the ViewModel from `DataContainer` alone. [CREAM-016](../../../docs/specs/EPIC-001-platform/CREAM-016-base-view-model.md) will give every ViewModel a container and have it take the container directly, through `BaseViewModel`.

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
- Every domain → UI conversion goes through the screen's `<Screen>UiTransformer`, which the screen container constructs. VM tests mock it; `<Screen>UiTransformerTest` tests it. See "UI transformers" in STYLE.md.
- One-time instructions to the screen go on an `events` flow, not in `UiState`. See "Events" in STYLE.md.
- Dependencies that don't come from `DataContainer` are consumer-scoped: construct them in the screen container and pass them through the constructor too.
- A screen container never holds a repository or anything app-scoped. Those come from `DataContainer`.
