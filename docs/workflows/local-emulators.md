# Local emulators

How a debug build runs against a backend on your machine, and what is still real while it does.
[functions/README.md](../../functions/README.md) is the backend's own reference: secrets, deploying,
callable wire formats, and invoking a callable by hand.

## What is local and what is real

```mermaid
flowchart LR
    subgraph device["Device or Android emulator"]
        app["Debug build"]
        link["Plaid Link SDK"]
    end
    subgraph machine["Development machine (npm run serve)"]
        fn["Functions emulator<br/>:5001"]
        fs[("Firestore emulator<br/>:8080")]
        authEmu["Auth emulator<br/>:9099, unused by the app"]
    end
    subgraph cloud["Real services"]
        auth["Firebase Auth<br/>production"]
        plaid["Plaid Sandbox"]
    end

    app -->|sign-in| auth
    app -->|"callables, 127.0.0.1:5001<br/>through adb reverse"| fn
    fn --> fs
    fn -->|"PLAID_ENV=sandbox"| plaid
    link --> plaid
```

| Piece | Debug build | Release build |
|---|---|---|
| Firebase Auth | Production | Production |
| Cloud Functions | Emulator on your machine | Deployed |
| Firestore (Plaid items) | Emulator, in memory | Production |
| Plaid | Whatever `functions/.secret.local` says, normally Sandbox | Whatever the deployed `PLAID_ENV` secret says |

Only calls to Cloud Functions are redirected, and only in the `debug` build type. Firebase Auth is
left alone, so a debug build signs in with real accounts.

## Running it

1. **Secrets.** Create `functions/.secret.local` with the four Plaid values, `PLAID_ENV=sandbox`.
   The emulator reads this file instead of Firebase's secret store. The exact contents are in
   [functions/README.md](../../functions/README.md#local-emulator-workflow).
2. **Start the emulators.** From `functions/`:
   ```sh
   npm install    # first time only
   npm run serve
   ```
   This compiles the functions and starts the Functions, Firestore and Auth emulators. The Emulator
   UI is at `http://localhost:4000`.
3. **Forward the port.** With the device or Android emulator connected:
   ```sh
   adb reverse tcp:5001 tcp:5001
   ```
   Repeat after every reconnect or reboot.
4. **Run the debug build** and sign in with a real account.
5. **Link an institution** with Plaid's Sandbox credentials: `user_good` / `pass_good`, MFA `1234`.

The emulated Firestore is in memory: stopping the emulators deletes every linked item, so link again
after a restart.

## How a call gets there

```mermaid
sequenceDiagram
    participant App as Debug build
    participant Auth as Firebase Auth (production)
    participant Adb as adb reverse
    participant Fn as Functions emulator
    participant FS as Firestore emulator
    participant Plaid as Plaid Sandbox

    App->>Auth: sign in
    Auth-->>App: ID token
    App->>Adb: callable to 127.0.0.1:5001, with the ID token
    Adb->>Fn: forwarded to the machine's port 5001
    Note over Fn: reads the uid from the token<br/>without verifying it
    Fn->>FS: read or write users/uid/items
    Fn->>Plaid: Plaid API call
    Plaid-->>Fn: result
    Fn-->>App: result
```

- `adb reverse` forwards the device's port 5001 to the machine's, so `127.0.0.1` works on a physical
  device and on the Android emulator.
- The Functions emulator does not verify ID tokens. A token from production Auth is accepted, and
  the function sees the real uid.
