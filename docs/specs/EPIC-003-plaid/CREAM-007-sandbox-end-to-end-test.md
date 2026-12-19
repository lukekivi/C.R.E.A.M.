---
id: CREAM-007
title: Manual Plaid Sandbox end-to-end test
status: done
created: 2026-10-19
depends-on: [CREAM-004, CREAM-005, CREAM-006, CREAM-014]
---

Walk the full flow against Plaid Sandbox on the emulators and fix anything that breaks. Sandbox credentials: institution "First Platypus Bank", `user_good` / `pass_good`.

## Checklist

1. Cold start, signed in → Home → Institutions → empty state.
2. FAB → Plaid Link → First Platypus Bank → `user_good` / `pass_good` → accounts appear grouped under the institution.
3. Tap a checking account → detail shows balance and sandbox transactions.
4. Pull to refresh on detail → no duplicates.
5. Force-stop, reopen → cached data shows immediately; refresh runs async.
6. Disconnect → confirm → list updates, Firestore item doc deleted, cached accounts/transactions for that item gone.
7. Sign out → sign in as a different user → no previous-user data visible.

## Out of scope

- Production Trial verification against real institutions (needs Plaid production approval).

## Notes

Walked on 2026-12-19 on a Pixel 9 Pro against the emulators. Steps 1–4, 6, and 7 passed as written. Step 5 showed cached data but ran no refresh. Three breaks, all fixed with this ticket:

- **No refresh on open.** Only pull to refresh fetched from the backend, so a returning user saw the empty state until they pulled. The institutions now refresh when a user signs in with email or Google, and at app start with a saved session. `observeInstitutionsWithAccounts` emits a load state (`Loading`, `Loaded`, `Failed`) with the cached institutions, so the screen shows progress and an inline error without starting a refresh itself.
- **Refresh never pruned.** `refreshInstitutions` only upserted, so institutions the backend no longer returned stayed cached. It now deletes the institutions and accounts missing from the backend's list. Overlapping refreshes (sign-in, pull to refresh, link) share one run, so an older list can't prune what a newer one wrote.
- **A stale institution couldn't be disconnected.** `disconnectInstitution` threw `not-found` for an item with no Firestore doc. It now returns `{ ok: true }`, since that item is already gone.

Re-walked with the fixes installed; all seven steps pass.
