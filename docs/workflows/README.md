# Workflows

How the app's main jobs run across the services involved: which service talks to which, in what
order, and what is stored where. [Architecture](../architecture.md) covers how the app's own code is
layered; these docs treat the app as one box.

| Workflow | Covers |
|---|---|
| [Authentication](authentication.md) | Sign-in, and how the backend knows the caller. |
| [Institution linking](institution-linking.md) | Linking an institution through Plaid Link, and disconnecting one. |
| [Institution refresh](institution-refresh.md) | How linked institutions, accounts and transactions are fetched from Plaid. |
| [Local emulators](local-emulators.md) | How a debug build runs against a backend on your machine, and what stays real. |

## The cast

```mermaid
flowchart LR
    app["App"]
    link["Plaid Link"]
    google["Google sign-in"]
    subgraph firebase["Firebase"]
        auth["Firebase Auth"]
        functions["Cloud Functions"]
        firestore[("Firestore")]
    end
    plaid["Plaid API"]

    app --> google
    app --> auth
    app --> functions
    app --> link
    link --> plaid
    functions --> firestore
    functions --> plaid
```

The app never talks to Firestore or to Plaid's API. Plaid Link runs on the device, collects the
user's bank credentials, and hands back a one-time token.

## Keeping these current

A workflow doc is part of the change that alters the workflow. If a PR changes which services talk
to each other, the order of steps, or what is stored where, it updates the doc and its diagram in the
same PR. Nothing in CI checks this;
[ADR 0005](../decisions/0005-workflow-docs-kept-current-by-convention.md) says why, and when that
should change.

Add a doc when the app gains a job that crosses services and isn't covered here. Write it the same
way:

- Participants are services. The app is one box: no classes, screens or UI state.
- Lead with one sequence diagram of what passes between the services.
- Follow it with a few lines on what is stored where, and nothing else.
- Link an ADR for the reasoning behind a decision instead of restating it.
