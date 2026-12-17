# Rules for this repo (set by Mahesh, 5 Dec 2026)

This file is kept identical in Woozypictures/hq and Woozypictures/hq-fit. Change both together.

## Three surfaces, one product
Woozy Fit (phone), HQ (phone and tablet) and the HQ Desktop artifact (claude.ai artifact 14ba5b27-7874-4cf5-831d-b1cf96e322ff) are one product.
- **Total parity:** the same look, colours, colour schemes, font (Google Sans, tabular numbers), card radius, glass, spacing, motion and haptics.
- **Shared UI changes go to all three in the same session.** This covers navigation, settings, headers, sheets, buttons and empty states.
- The desktop looks identical to HQ on the tablet. It uses the same top bar, the same tabs (Home, Life, Health, Career, Create) and the same cards. Fit's pages (Workout, Nutrition, Body) sit under Health.
- On phones, both apps keep the floating glass pill. At 840 dp and wider (tablet, desktop), the top bar replaces it (set 17 Dec, after Pebble Planner): the name and beta tag, the tabs as a glass pill, then search, quick add, notifications, day or night and the profile on the right; the tab's pages as underlined tabs below, with the date on the right. It is GlassTopBar in GlassNav.kt, which stays byte-identical between the two apps apart from the package line.
- Everything syncs. Fit owns training, food, water and body data. Notion owns tasks and pages. The desktop writes through the HQ Fit Inbox and reads HQ Fit Sync.

## Every release
- Audit the change before pushing:
  - **Bugs:** build green on CI, then read the diff for logic errors.
  - **AI-slop:** no em-dashes anywhere in the UI or docs; no filler side labels next to titles; no stock phrases; plain UK English.
- Note what was checked and what was not in HANDOVER.md. Never claim an on-device test that did not happen.
- Never start a real workout to test.

## Privacy and security
- Repos are private. Notion and Drive stay private. Nothing personal is ever written to a public place (GitHub Pages, public gists, logs).
- No tokens, keys, passwords or personal data in the repo, CI logs, build-log branch or docs. The signing key is only in GitHub secrets (`HQ_KEYSTORE_B64`, `HQ_KEYSTORE_PASS`).
- Never change the package ids or the signing key.
- Apps:
  - `allowBackup=false`.
  - Providers are protected by signature permissions.
  - No cleartext traffic.
  - The Notion token lives only in private app storage.
  - Fit's database is encrypted (SQLCipher).
- The desktop artifact stays owner-only. It must never be shared publicly, because it reads Notion and Calendar through Mahesh's own connectors.
- Backups:
  - Monthly Notion backup workflow (see BACKUPS.md in hq).
  - Fit's encrypted backup and recovery key.
  - Keep both working.

## Style
- Short, plain answers.
- No em-dashes.
- Keep every colour scheme selectable.
- No grey ripple; give a haptic tick instead.
