# Institution refresh

How linked institutions, their accounts and their transactions get onto the device. A refresh runs
when a user signs in, after an institution is linked, and on pull to refresh.

```mermaid
sequenceDiagram
    participant App
    participant Fn as Cloud Functions
    participant Store as Firestore
    participant Plaid as Plaid API

    App->>Fn: listInstitutions
    Fn->>Store: read this uid's items
    Store-->>Fn: item ids, access tokens
    loop each item
        Fn->>Plaid: get accounts (access token)
        Plaid-->>Fn: accounts, balances
    end
    Fn-->>App: institutions with accounts

    loop each institution
        App->>Fn: syncTransactions (item id, cursor)
        Fn->>Store: read access token
        loop while Plaid has more
            Fn->>Plaid: sync transactions from cursor
            Plaid-->>Fn: added, modified, removed, next cursor
        end
        Fn-->>App: changes, new cursor
    end
```

- The device keeps a local copy of institutions, accounts and transactions. The backend stores only
  the Plaid items.
- Balances come live from Plaid on every refresh.
- The transaction cursor lives on the device, not the backend. No cursor means Plaid returns the full
  history. See [ADR 0001](../decisions/0001-cursor-owned-by-caller.md).
- `listInstitutions` fails as a whole if Plaid fails for any one item.
