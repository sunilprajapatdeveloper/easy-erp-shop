# CLAUDE.md

Claude Code entry point for EasyErpShop. **The canonical agent instructions are in [AGENTS.md](AGENTS.md)** — read it first and follow its reading order. This file adds only Claude Code specifics and never overrides AGENTS.md or the governance documents.

## Claude Code specifics

- Platform: Windows; use `gradlew.bat` from `backend/` and `npm`/`npx` from `frontend/`. Docker Desktop must be running for Testcontainers-based backend tests.
- The user's global Claude instructions (toolchain, simplicity, design) apply alongside this file; where they conflict with the authorization rules in [IMPLEMENTATION_GATES.md](docs/08-governance/IMPLEMENTATION_GATES.md), the gates win for this repository.
- Use the task list to mirror the active task's implementation steps from [NEXT_TASK.md](docs/08-governance/NEXT_TASK.md).
- Do not commit, push or open pull requests unless the owner asks in the current conversation.
- Keep scratch files in the session scratchpad, not in the repository.
- `graphify-out/` does not exist; the repository (~1,600 tracked files) may justify graphify later, but it is not configured — do not install hooks without owner approval.

## Quick links

[CURRENT_STATE](docs/08-governance/CURRENT_STATE.md) · [NEXT_TASK](docs/08-governance/NEXT_TASK.md) · [RULES](docs/05-engineering/RULES.md) · [MEMORY](docs/05-engineering/MEMORY.md) · [PHASES](docs/07-planning/PHASES.md) · [DECISION_LOG](docs/08-governance/DECISION_LOG.md)
