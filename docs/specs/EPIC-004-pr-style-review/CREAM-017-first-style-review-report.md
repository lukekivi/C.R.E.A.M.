---
id: CREAM-017
title: Run the first style-review report and file its fixes
status: todo
created: 2026-12-13
depends-on: [CREAM-012]
---

The category database has findings from PRs #7–#18. Run the first report and turn its recurring categories into source fixes, so they stop being caught in review.

## Scope

- Run `scripts/style-review/report.py` (defaults: `--days 90 --threshold 3 --examples 3`; see [docs/style-review.md](../../style-review.md#6-report)).
- For each recurring category, decide whether its suggested fix (document, lint, fix skill, or clarify) is right, and file a ticket for each accepted fix in the epic that owns it.
- Read the reviewer notes for conventions that keep coming up as unclear, and file tickets for those too.
- Merge near-duplicate categories by hand in the Firebase console if the report shows fragmentation.
- Record what the report showed in this ticket's notes: top categories, which got tickets, and which were dismissed and why.

## Out of scope

- Doing the fixes. Each one is its own ticket.

## Notes

- Known first candidate: the `cream-viewmodel` skill's template breaks the ViewModel constructor, expression-body, and KDoc conventions.
