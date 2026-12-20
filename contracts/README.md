# Callable contracts

One JSON fixture per Cloud Functions callable in [`functions/`](../functions), named after the callable. Each describes that callable's response as the server returns it, not as any one client reads it.

Both sides test against these files:

- `functions/test/contracts.test.ts` (`cd functions && npm test`) runs each real callable and fails unless its response has exactly the fixture's keys. It also fails if a callable exported from `functions/src/index.ts` has no fixture here, or a fixture has no callable.
- `:remote-datasource` unit tests load them from the test classpath and parse them with `InstitutionTransformer`. The client ignores `disconnectInstitution`'s response, so only the server side reads that fixture.

So a key renamed on one side and not the other fails a test.

## Rules

- **Keys, not values.** The server test compares key paths at every nesting level: nothing missing, nothing extra. Values are examples.
- **Every key present.** Nullable fields hold a realistic non-null value, and every array holds at least one element, so every nested key is pinned. The key-path check rejects a fixture with an empty array. Callables always send nullable keys, as `null` when there is no value, never omit them.
- **Change a fixture with its callable.** Editing a callable's response means editing its fixture in the same change, then fixing whichever client parser the tests flag.
