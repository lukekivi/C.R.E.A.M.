# Authentication

Firebase Auth owns the session. The backend trusts nothing but the ID token Firebase Auth issues.

```mermaid
sequenceDiagram
    participant App
    participant Google as Google sign-in
    participant Auth as Firebase Auth
    participant Fn as Cloud Functions

    alt email and password
        App->>Auth: email, password
    else Google
        App->>Google: request sign-in
        Google-->>App: Google ID token
        App->>Auth: Google ID token
    end
    Auth-->>App: session (Firebase ID token)

    Note over App,Fn: every later backend call
    App->>Fn: request + Firebase ID token
    Fn->>Fn: verify token, read uid
    Fn-->>App: data scoped to that uid
```

- Registration is the email and password path: Firebase Auth creates the account and returns a
  session in one step.
- Firebase keeps the session on the device. Relaunching the app restores it without a new sign-in.
- Sign-out ends the session on the device. Nothing on the backend changes.
