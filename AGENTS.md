# Agent instructions

- Preserve offline-first operation, user data ownership, and independent operation without Lunar Shell.
- Keep UI separate from domain, persistence and export logic. Use stable IDs and versioned schemas.
- Never claim untested functionality. Run relevant tests and report blockers, changes and results.
- Avoid destructive migrations; test backup and restore. No secrets in repository or logs.
- Android scoped storage; no mandatory root or broad storage permissions. Explicit consent for external AI and sensitive actions.
- Follow docs/ROADMAP.md; do not implement deferred ecosystem integration without approval.
- Keep documentation current; prefer small reviewable changes.

## Mandatory Lunar ecosystem standard
- Follow the approved [Lunar design system](https://github.com/Andreyfdfd/MusicLocal/blob/main/docs/lunar-flow/design-system.md) and [design tokens](https://github.com/Andreyfdfd/MusicLocal/blob/main/musiclocal/design_tokens.json); audit upstream standards before implementation. These override provisional mockup colors.
- Original Lunar Cat is mandatory in every Lunar ecosystem app, including Notes. Reuse verified original assets, not generated substitutes; verify provenance and licensing. Keep mascot unobtrusive, respect reduced motion and accessibility. Distinct product launcher icon.
- Keep main stable; use feature branches for implementation. RU/EN localization, isolated test profiles, synthetic fixtures, no mandatory telemetry. Report actual build/test results and active processes.

## Lunar Open Source — обязательный стандарт (решение владельца 2026-12-16)

- MIT утверждена для собственного кода и документации Lunar, на которые владелец вправе выдавать лицензию. Сохраняй корневой LICENSE и существующие авторские уведомления. Не перелицензируй сторонний код, ресурсы или чужие вклады без разрешения.
- При начале следующей задачи проверь LICENSE, README (RU/EN), метаданные пакетов и раздел «О приложении»: укажи MIT для собственного кода, ссылку на LICENSE и отдельные условия сторонних компонентов. Удали устаревшие сообщения об ожидании выбора лицензии.
- Перед публикацией сборок проведи аудит зависимостей, ресурсов и транзитивных лицензий. Соблюдай GPL/LGPL и иные применимые условия, предоставляй соответствующие исходники и уведомления, когда это требуется. MIT собственного кода не означает MIT всей сборки. Не объявляй релиз готовым до выполнения этих обязанностей.
- Lunar Live Validation: резервирование, изолированные тесты, прогресс PowerShell, откат при провале и автоматический запуск приложения после успешных проверок для визуальной приёмки (где применимо).
- Стандарт действует только для MusicLocal, LunarDownloader, LunarConverter, LunarShell, Lunar-Web, LunarBooks и будущих явно утверждённых продуктов Lunar; не распространяй его на независимые проекты.

## PC-first Development & Validation (owner requirement, 2026-12-17)
- Current primary development, builds, tests and visual acceptance run on owner's Windows PC using existing connected local tooling. Inspect established MusicLocal Android scripts and workflows before introducing alternatives. Discover actual SDK/JDK/ADB/emulator/device availability; do not assume remote GitHub access implies local PC access.
- GitHub Actions is supplementary, not a substitute for local acceptance. Use isolated profiles, backups, progress-reporting PowerShell, checksums and actual test logs. Use emulator or connected Android device when available; distinguish emulator from physical-device results.
- Future: after Lunar Shell Windows matures and Android port exists, evaluate on-device agent-driven repository work, testing and builds. Preserve portable CLI workflows; no mandatory root. Validate Android toolchain limitations before promising full parity.
