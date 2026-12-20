---
id: CREAM-019
title: Document the app's main workflows
status: done
created: 2026-12-20
---

`docs/architecture.md` says how the code is layered, but nothing describes how the app, Firebase and Plaid work together at runtime. Add workflow docs, with mermaid diagrams, for the app's main jobs, and a rule for keeping them current.

## Scope

- `docs/workflows/`: an index, plus authentication, institution linking, institution refresh, and local emulators.
- A "Workflows" section in `AGENTS.md` and a pointer in the root `README.md`.
- [ADR 0005](../../decisions/0005-workflow-docs-kept-current-by-convention.md): the docs are kept current by convention, with triggers for adding agentic enforcement later.

## Out of scope

- CI enforcement of doc upkeep.
- Code changes.

## Done when

- Each workflow has a doc that leads with a sequence diagram of what passes between the services.
- `AGENTS.md` tells agents to read the relevant doc before changing a flow and to update it in the same PR.
