# Foundation specification

Status: proposed implementation baseline, 2026-12-17. No build verified.

## Stack
Kotlin, Compose, Room/SQLite FTS, Coroutines/Flow, DataStore, WorkManager only for deferrable work, SAF, Android Keystore. Proposed minSdk 29; choose current compatible pinned SDK/AGP/Kotlin versions after tooling check. GitHub Actions for lint, unit tests and debug APK. No release signing secrets in git.

## Structure
Start with :app and pure Kotlin :core:domain; split document/export module when justified. App packages ui, data, platform, export. Domain exposes repository interfaces and use cases; dependencies point inward. No direct UI database access. Stable UUIDs. Notes contain title, versioned structured content, timestamps, folder, pinned flag, trash timestamp; tags many-to-many; attachment metadata and app-private files. FTS indexes plain text, not protected notes. Transactional saves, debounced edits plus lifecycle flush, recovery drafts, migration tests. Backups versioned with checksums and safe restore staging. No broad storage permissions.

## UX
Home: search, recent/pinned notes, folder and tag filters, list/grid, prominent new-note action. Editor: title, content, contextual toolbar, save state, undo/redo, export menu; system back must preserve draft. Library/settings: trash, backup, theme, privacy. Use approved Lunar tokens from MusicLocal: #0C0C0F/#111114 backgrounds, #19191D cards, #FFDF00 accent, #FFFFFF/#B8B8C0/#8C8C96 text; original Lunar Cat mandatory, verify asset provenance; no generated substitute; light/system themes; accessible contrast, 48dp touch targets, font scaling, TalkBack, reduced motion. Unique note icon, not Music moon. Russian and English resources. No account or onboarding barrier.

## First implementation slices
1. Reproducible Gradle project, wrapper, CI and smoke test.
2. Domain model and Room persistence, CRUD, search, trash, autosave and tests.
3. Compose home/editor, navigation, folders/tags and accessibility.
4. Backup/restore, TXT/MD export and reliability tests; rich document exports in Beta.
5. Debug APK, device acceptance and profiling.

## Acceptance
Create/edit/search/delete/restore offline; process-death recovery; no data loss on tested backup roundtrip; Cyrillic and Unicode; 10k note dataset; no mandatory network. Measure startup and frame timing on target device rather than claiming targets. Document future agent capabilities only; no exposed IPC in Alpha.
