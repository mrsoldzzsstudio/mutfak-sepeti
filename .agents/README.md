# .agents — Mutfak Sepeti Planning Workspace

All planning, decisions, and specs for **Mutfak Sepeti** (`com.mutfaksepeti.app`) live here.
Agents MUST read this folder before touching code and MUST NOT start a gate until the previous gate is approved by the product owner.

## Gate Protocol

1. Every unit of work belongs to a gate in [`plan.md`](plan.md).
2. A gate starts only when its status is `APPROVED` in `plan.md`.
3. Architectural changes require a new ADR in [`adr/`](adr/), never silent edits.
4. Tasks are tracked in [`tasks.md`](tasks.md). Agents update status, never delete rows.
5. Language rule: **identifiers, code, and docs in English. All user-facing copy in natural Turkish**, sourced only from [`specs/copy-deck-tr.md`](specs/copy-deck-tr.md).

## Index

| Path | Purpose |
|---|---|
| [`plan.md`](plan.md) | Roadmap, gates, decision log |
| [`tasks.md`](tasks.md) | Task board |
| [`adr/`](adr/) | Architecture Decision Records |
| [`specs/data-model.md`](specs/data-model.md) | Backend + local data model, price resolver, basket engine |
| [`specs/staples-catalog.md`](specs/staples-catalog.md) | Canonical staples list (seed data) |
| [`specs/copy-deck-tr.md`](specs/copy-deck-tr.md) | Turkish UI copy, notifications, Play listing |
