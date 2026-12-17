# Agent instructions

- Preserve offline-first operation, user data ownership, and independent operation without Lunar Shell.
- Keep UI separate from domain, persistence and export logic. Use stable IDs and versioned schemas.
- Never claim untested functionality. Run relevant tests and report blockers, changes and results.
- Avoid destructive migrations; test backup and restore. No secrets in repository or logs.
- Android scoped storage; no mandatory root or broad storage permissions. Explicit consent for external AI and sensitive actions.
- Follow docs/ROADMAP.md; do not implement deferred ecosystem integration without approval.
- Keep documentation current; prefer small reviewable changes. Do not select a license without owner approval.
