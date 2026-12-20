# ADR 0005 — Workflow docs are kept current by convention, not by CI

- **Status:** Accepted
- **Date:** 2026-12-20
- **Affected components:** `docs/workflows/`, `AGENTS.md`, PR review

## Context

[`docs/workflows/`](../workflows/README.md) describes how the app's main jobs run end to end, with diagrams. Such docs are only worth having while they match the code, and nothing forces that: a PR can reorder a flow's steps and leave its doc describing the old order.

The style reviewer does not help. It excludes docs by design (`EXCLUDED_PATHS`; see [style review](../style-review.md)), and whether a doc still describes the code is a correctness question, not a style one.

Options considered:

- **A. Convention.** A rule in `AGENTS.md` and the workflows index: a PR that changes a flow updates its doc.
- **B. Path check.** Each doc lists the source globs it covers; a CI script comments when a PR touches covered code but not the doc. Deterministic, but most edits to covered files don't change a flow, so most comments would be noise.
- **C. Doc-drift reviewer.** A second CI agent, modelled on the style reviewer, that reads the diff and the covering doc and reports where the doc is now wrong. Accurate; costs tokens per PR and another pipeline to maintain.
- **D. Scheduled drift check.** An agent that periodically verifies the docs against the code and opens a fix PR.
- **E. PR template checkbox.**

## Decision

Option A. The rule lives in [`AGENTS.md`](../../AGENTS.md) and in the [workflows index](../workflows/README.md): read the relevant workflow doc before changing a flow, and a PR that changes which services talk to each other, the order of steps, or what is stored where updates the doc and its diagram.

No CI enforcement. The repo has one maintainer, a handful of workflow docs, and most changes are written by agents that load `AGENTS.md`, so the rule reaches the author of nearly every change.

## Consequences

### Wins

- No pipeline, tokens, or noise.
- The rule sits where agents already read.

### Tradeoffs accepted

- Drift is caught only by whoever notices. A stale diagram can mislead until then.
- Nothing measures how often the rule is missed.

## Triggers to revisit

Agentic enforcement (option C, or D if per-PR cost matters) becomes worth its cost when the app is more active:

- More than one regular contributor, or PRs merging faster than one person reads them.
- A workflow doc is found stale after a merged PR more than once.
- The number of workflow docs grows past what a reviewer keeps in their head.

Option B is a cheaper step only if its comments would be mostly right; a `covers:` list per doc is also what option C would need to pick the doc to check.
