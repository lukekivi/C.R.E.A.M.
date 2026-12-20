# Institution linking

Linking connects one of the user's banks to their account through Plaid. Three tokens change hands,
arranged so the one that can read bank data never reaches the device.

## Linking

```mermaid
sequenceDiagram
    participant App
    participant Link as Plaid Link
    participant Fn as Cloud Functions
    participant Plaid as Plaid API
    participant Store as Firestore

    App->>Fn: createLinkToken
    Fn->>Plaid: create link token for this uid
    Plaid-->>Fn: link token
    Fn-->>App: link token

    App->>Link: open with link token
    Note over Link: user picks a bank<br/>and enters credentials
    Link-->>App: public token

    App->>Fn: exchangePublicToken (public token)
    Fn->>Plaid: exchange public token
    Plaid-->>Fn: access token, item id
    Fn->>Store: save access token at users/uid/items/itemId
    Fn-->>App: item id
```

The app then runs an [institution refresh](institution-refresh.md) to fetch the new institution's
accounts and transactions.

| Token | Issued by | Kept |
|---|---|---|
| Link token | Plaid, via Cloud Functions | Device, single use |
| Public token | Plaid Link | Device, single use |
| Access token | Plaid, via Cloud Functions | Firestore only |
| Item id | Plaid | Firestore and the device |

An item is Plaid's name for one user's connection to one bank. The item id is the only handle the
app holds.

## Disconnecting

```mermaid
sequenceDiagram
    participant App
    participant Fn as Cloud Functions
    participant Store as Firestore
    participant Plaid as Plaid API

    App->>Fn: disconnectInstitution (item id)
    Fn->>Store: read access token
    Fn->>Plaid: remove item
    Fn->>Store: delete users/uid/items/itemId
    Fn-->>App: ok
```
