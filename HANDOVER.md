# HQ handover (for audit)

Owner: Mahesh Sharma. Written 10 Nov 2026. Personal system, single user, nothing is shared or public except the widget pages. No secrets are in this file or in the repo.

## 18 Dec (later): Fit and health data to the desktop through Drive
- HQ writes phone-fit.json and phone-health.json to the Drive folder HQ (when signed in on Create > Notes), and reads the newest desk-inbox-*.json for desktop changes. Notion's HQ Fit Sync, Health and Inbox pages are used only while Drive is not signed in.
- Desktop: reads those two files every minute and on refresh; writes desk-inbox-<time>.json (older ones trashed) through the same retry queue as other changes.
- Checked: CI green on HQ and Fit; desktop against a pretend Drive (Fit templates and health arrive, inbox file written, second change replaces the first file). Not checked: the real round trip, a Fit change made on the desktop reaching the phone, or Fit's own Drive sign-in on a phone.

## 18 Dec: Notes through Google Drive (first piece of HQ owning its data)
- Notion is no longer the data store. HQ keeps notes on the phone, Google Drive is the sync hub (folder HQ), the NAS pulls from Drive later.
- Phone: Create > Notes (Notes.kt, Drive.kt). Signs in with Google's full Drive scope, short-lived tokens held in memory only. Writes phone-notes.json, reads the newest desk-notes file.
- Desktop: Create > Notes. The Drive tool cannot overwrite, so each save creates a new dated desk-notes file and trashes the older ones. Reads phone-notes.json.
- Merge: newest title and body win per note; when both sides edited the body, the other body is kept under Earlier versions (max 5); a delete holds unless the note is edited after it.
- Checked: CI build green on both commits; merge rules covered by six unit tests in NotesMergeTest (written, run by CI); the desktop against a pretend Drive in a browser (new note, edit, phone edit arriving, delete, accents). Not checked: Google sign-in on a real phone, the real Drive round trip, the shape of download_file_content inside the artifact.

## 1. Goal

One hub for Mahesh's life with the least upkeep. Notion holds the data. A personal Android app ("HQ") is the one-page summary: tap Refresh, it pools everything, and tapping any item opens the right Notion page or app. A matching home-screen widget replaces three Notion widgets.

## 2. Pieces and where they live

| Piece | Where | Notes |
|---|---|---|
| Notion workspace | DASHBOARD page `ea4d45cd57594ee7987f9120609c8293` | Hubs: T O D A Y, L I F E, H E A L T H, C A R E E R, C R E A T E |
| HQ Android app + widget | GitHub `Woozypictures/hq` (private), branch `main` | Kotlin + Jetpack Compose, package `uk.woozy.hq` |
| Builds / releases | GitHub Actions `.github/workflows/build.yml` | Signed APK published as a release `v0.<run>`; build log pushed to orphan branch `build-log` |
| App updates on phone | Obtainium, pointed at the private repo with a read-only fine-grained GitHub token | |
| Web widgets for Notion embeds | GitHub Pages, repo `Woozypictures/widgets` (public) at `woozypictures.github.io/widgets/` | clock, life, weather, pomodoro, countdown (`countdown.html?t=<name>&d=<YYYY-MM-DD>`) |
| Morning refresh | Scheduled Claude task "Morning Notion refresh", id `trig_018caKbH6bTmSAmBG1oKzx2p`, daily 06:43 Europe/London | Writes Today page content and the HQ Feed page |
| HQ Feed | Notion page `4144afc9-3b00-8116-889c-f5fc44bf53df` under T O D A Y | One JSON code block read by the app |
| Old HQ artifact | https://claude.ai/artifact/5ahzkqtsMjKSjEyTjjdJ5t | Lore Club HQ Basic. Superseded, retire when Mahesh says so. Its look is the app's "HQ" theme |
| Phone widgets (not ours) | KWGT "Frosted Glass" pack, 26 presets | Reference for the widget look only |

## 3. Data flow

Live from the phone each refresh (and every 30 minutes via WorkManager):
- Notion API (needs an internal "API token" connection named HQ, added to DASHBOARD so access inherits to child pages): tasks, countdowns, HQ Feed. Notion-Version `2025-09-03`, queries use `data_sources/{id}/query`.
- Health Connect (read): steps, sleep, resting HR, weight, active/total calories, nutrition. Samsung Health and Cronometer feed Health Connect.
- Calendar provider (read, next 3 days).
- open-meteo (Slough: 51.51, -0.59).

Only via the morning Claude task (written to HQ Feed JSON): YouTube stats (vidIQ), Instagram stats (vidIQ, currently null), emails needing a reply (Gmail, read-only), heads-up notes.

HQ Feed JSON shape:
```
{"updated":"YYYY-MM-DDTHH:MM",
 "youtube":{"channel","subs","views","videos","views30","subs30"},
 "instagram":{"handle","followers","posts","reach30"} | null,
 "emails":[{"from","subject","url"}],
 "notes":["..."]}
```

Notion IDs used by the app (all in `Sources.kt`, object `Links`, `NotionSrc`):
- T A S K S data source `b9b6a15d-50d6-46bd-901b-0b332aba7157` (DB `89e4f6a36ea9414ca8b4684774ec4284`). Properties: Task, Area (Flat, Health, CIMA, Content, Money, Life admin, Work, Music), Status, Impact, Urgency, Energy fit, Time, Due, Notes, formulas Score and Lane (Do now >= 20, Schedule >= 8, Park, Done).
- Countdowns data source `7ec5d191-6cfa-4977-953f-9889beef130a`: Event, Date, Show on Today, Source, formula Days left.
- Hub child page IDs are hard-coded in `Links`. If Mahesh renames or moves pages, the IDs still work; if he deletes and recreates, they break.

## 4. App structure (`app/src/main/java/uk/woozy/hq/`)

- `Model.kt`: data classes, `Store` (SharedPreferences: Notion token, birthday, step goal, theme, last snapshot JSON).
- `Sources.kt`: `NotionSrc`, `WeatherSrc`, `CalendarSrc`, `HealthSrc`, `Repo.refresh` (parallel fetch; a failed source keeps its last good value and records a short error), `friendly()` error text.
- `MainActivity.kt`: Compose UI. Tabs Home, Life, Health, Career, Create. Themes "hq" (cream, tab colours, Hanken Grotesk) and "frosted" (dark #2e2e2e glass, ProductSans). `open()` sends Notion links to the Notion app via `notion://` with package `notion.id`, falling back to the browser.
- `HqWidget.kt`: 3x1 widget drawn to a bitmap in the Frosted Glass style (fill 5%>22% white gradient, rim 23%>38%, 30-square bar, ProductSans). Always frosted.
- `RefreshWorker.kt`: 30-minute periodic refresh.
- Min SDK 28, target 35. Health Connect permissions declared in the manifest.

## 5. Build, signing, updates

- CI builds on every push to `main` and on manual dispatch. Version code = run number.
- Signing key: a self-signed RSA key. It is NOT in the repo. It lives in GitHub Actions secrets `HQ_KEYSTORE_B64` and `HQ_KEYSTORE_PASS`. A copy was generated in the Claude container's scratch space and given to Mahesh as a text file. **Risk:** if both the secret and Mahesh's copy are lost, future builds will have a new signature and Obtainium/Android will refuse to update in place (uninstall and reinstall needed). Audit item: confirm Mahesh keeps a backup.
- First build succeeded (v0.1), second (v0.2) succeeded. Neither the compile nor the UI was run on a device by Claude; Mahesh installed and confirmed it boots.
- Build log for debugging: `git fetch origin build-log && git show origin/build-log:build.log`.

## 6. Decisions and constraints

- Single user, personal use, sideloaded. No Play Store.
- Gmail, Calendar, vidIQ are only reachable through Claude connectors, which only work in Claude sessions. That is why those items arrive through the morning task and the Notion feed page, not live in the app.
- Mahesh does not want an extra dashboard to maintain, and wants the fewest inputs. Retire redundancy rather than add it.
- Kept after review: Moodboard, Fitness, Goals, Reading, Habits, Apartment (name kept), Portfolios, Healthcare, Travel, Content, Finances, Music. CIMA is to be used heavily.
- Trashed (30-day recovery): House, Shopping, Food, Energy DB, Ideabox DB. Wix widget site blanked.
- Style preferences: letter-spaced titles ("T O D A Y") for his own pages; no em-dashes; £ in thousands in finance commentary.

## 7. Known issues and open items (audit these first)

1. vidIQ Instagram: Mahesh says it is connected on the vidIQ website, but `vidiq_instagram_connected_accounts` fails with a schema error (the account record is missing tokenStatus, accessLevel, ownerInsightsAvailable, publishingAvailable, fallbackReason). Without `platformAccountId` the owner-insights call cannot run. Instagram stays null in HQ Feed until this is fixed. Possible vidIQ-side bug or a stale link record.
2. Notion deep links: before v0.3 `https://www.notion.so/...` links opened in Chrome. v0.3 switches to `notion://` with package `notion.id`. Needs on-device confirmation on Samsung S25 Ultra / One UI 8.5.
3. Notion connection access: tasks/countdowns/feed fail with "can't see that page" until the HQ connection is added to DASHBOARD. Mahesh reports this is now sorted.
4. Health Connect: aggregation and background read are untested on device. The README for the KWGT pack notes the same for its own formulas.
5. Not yet reworked in Notion: CIMA as a study tracker, Finances, Fitness weekly log, Goals, Travel (a Wanderlog link property; the Wanderlog MCP is unofficial and meant to run locally), Habits extra columns (hide, do not delete).
6. Old HQ artifact and any leftover Wix site not yet formally retired or deleted.
7. The morning task prompt now includes the HQ Feed step. First scheduled run with it is 11 Nov 06:43. Verify the JSON it writes parses (the app ignores a malformed feed and shows the last good one).

## 8. Suggested audit checklist

- Security: no tokens or keystore in the repo (`git log -p` and `git grep -i "password\|secret\|ntn_"`). Notion token is stored only in the app's private SharedPreferences. The GitHub token Obtainium uses should be fine-grained, read-only, repo `hq` only.
- Permissions: only INTERNET, READ_CALENDAR and Health Connect read permissions are declared. Confirm nothing broader.
- Correctness: `NotionSrc.prop()` handling of formula and date fields; countdown day maths use Europe/London; calendar all-day time-zone shift in `CalendarSrc`; Health aggregation time ranges.
- Failure handling: each source fails independently and keeps the last good value; check the Needs attention card on Home shows real reasons.
- Reliability: WorkManager 30-minute refresh versus Samsung battery restrictions (the app may need "Unrestricted" battery).
- Maintainability: hard-coded Notion IDs in `Links`; consider reading hub children from the API instead.
- Cost/usage: the morning task runs on a Claude model and several connectors every day; confirm it fits the plan's usage.

## 9. v0.4 changes (ChatGPT audit spec)
- Settings screen (full page, accordion): General, Health targets, Home cards, Refresh, Notifications, Connections, Advanced. Stored in separate prefs file `hq_settings` (JSON); theme and step goal migrated from old prefs once, old values untouched.
- Defaults: theme HQ, Celsius, km, kg, GBP, DD/MM/YYYY, Europe/London, week Monday, 24h; steps 10,000, sleep 8h; calories/protein/fibre/water/weigh-ins unset (shown without a target); auto refresh on, 30 min, refresh on launch on, keep last data on, show errors on; all notifications off.
- Home cards (order and visibility configurable): Priority tasks, Steps, Sleep, Resting HR, Upcoming events, Countdowns, HQ Feed, Weather. Problems banner appears when a source fails.
- Health tab: steps, sleep, RHR, weight, nutrition (calories, protein, fibre), calories burned, weekly overview (7/30 days, "n of N days" notes, missing days never counted as zero). Each card shows recorded time and last Health Connect read.
- Health Connect aggregation logic unchanged. Extra reads (protein, fibre, history) live in HealthExtra.kt.
- Diagnostics: per-source last attempt/success/status/error in Status.kt; failure keeps cached data. Shown in Settings > Advanced.
- Notifications: optional, once per day each, POST_NOTIFICATIONS requested only when one is switched on.
- Font: Google Sans (SIL OFL 1.1, from @fontsource/google-sans 5.3.2) bundled for both themes; licence in assets/licenses. Hanken Grotesk removed. Widget still uses Product Sans from the owner's KWGT pack (proprietary, private repo, personal use); decide whether to switch it.
- Not done: water reading, charts, drag reorder (up/down used), distance/currency are saved but unused, 06:43 is the Claude scheduled task not an app timer.
- Build: GitHub Actions run 5 succeeded. Not tested on a device.

## 10. v0.5 to v0.7 (Nov 2026)
- Colour schemes ported from the HQ artifact (16 + Frosted), Appearance setting (match phone / light / dark; dark variant derived for light schemes). Font unchanged.
- Pull to refresh; long-press any card on any tab to drag-rearrange (per-tab order saved in settings).
- Tabs have icons and sub-page chips (Life: Apartment, Finances, Travel, Healthcare, Archive; Health: Fitness, Habits; Career: CIMA, Portfolios, Goals, Be Greater; Create: Content, Music, Moodboard, Reading). Sub-pages read the Notion page blocks (blocks/{id}/children, cached) and show child pages as cards plus tasks by area. Hub links removed.
- Home: steps/sleep/heart rate as 3 small cards (can be made wide), Calories and macros card (Cronometer-style via Health Connect: energy, protein, net carbs, fat), events toggle (Today / This week / This month; week and month = all-day only), countdowns open the matching calendar event, weather opens the weather app, YouTube/Instagram tiles open the apps, Samsung Health deep links (shealth://tracker.*, UNVERIFIED, falls back to launching the app).
- Targets: Health Connect and Cronometer expose no targets, so they are settings. Calories 2297, protein 150, net carbs 260, fat 70 seeded once from the Cronometer screenshot.
- Instagram: vidiq_instagram_connected_accounts is broken on vidIQ's side; the morning task now uses vidiq_social_account_list + vidiq_instagram_owner_insights (0 credits). Feed JSON gained youtube.handle.
- Notion: Archive moved under LIFE; Notes page removed from the app; the Notes page itself still exists in Notion (trash denied by the tool, delete by hand).
- Build: GitHub Actions run 11 succeeded. Not tested on a device.

## 11. v0.8 and current state (11 Nov 2026) - READ THIS FIRST, it supersedes older sections where they differ
- Latest build: GitHub Actions run 13 (v0.8, sha 04b2f30) succeeded. Install via Obtainium. Not verified on device by Claude.
- v0.8 changes: edit/wiggle mode scrolls (cards move by a corner drag handle only; page scrolls normally); tabs and sub-page chips scroll sideways in one row; Portfolios moved from Career to Life; Healthcare renamed Personal care (app and Notion). Current sub-pages: Life = Apartment, Finances, Travel, Personal care, Portfolios, Archive; Health = Fitness, Habits; Career = CIMA, Goals, Be Greater; Create = Content, Music, Moodboard, Reading.
- Task list area grouping (Flat, Life admin, Money etc) and lane grouping (Do now / Schedule / Park) both exist.
- Instagram now flows via the morning task (vidiq_social_account_list + vidiq_instagram_owner_insights): woozypictures, 738 followers, 6 posts, 494 reach (30d).
- Look and interaction rules Mahesh has asked for (reuse in the fitness app): cream HQ look default plus Frosted glass; 16 colour schemes (colours only, never layout); appearance match phone/light/dark; one font (Google Sans, tabular numerals); tab icons; 30-square progress bars; Cronometer-style nutrition (3 rings + macro bars); weekly chart with dashed target line and vs-last-week; pull to refresh with no refresh button or helper text; long-press wiggle rearrange on every tab with corner drag handle, per-tab order saved; small/wide toggle for vitals cards; settings drag-to-reorder with show switches; tap-through to the right app (Notion, Gmail, calendar event, weather, YouTube, Instagram, Samsung Health, Cronometer); problems banner only on failure; notifications off by default, max once a day; keep it simple, short replies, low maintenance.
- Targets cannot be read from Health Connect or Cronometer, so they are Settings fields (calories 2297, protein 150, net carbs 260, fat 70, steps 10000, sleep 8h).

### Merge with the Fitness HQ app (planned, new chat in this project)
- Plan: Mahesh will start a new chat in the DASHBOARD project, give it this handover plus claude/hq-fit-handover.md, and update both apps together so they share look, settings, theme code and interactions. Decide there whether to keep two apps or fold Fitness in as a tab; Fitness replaces Everfit and Cronometer eventually.
- Shared code worth extracting first: Theme.kt (themes, Google Sans), Settings/SettingsStore, Draggable/Rearrange, Header/Tabs, Status/Diag, Notifier, open*() link helpers.
- Overlap to resolve: nutrition and Health Connect reads (HealthSrc, HealthExtra) should live in one place; Health tab Fitness/Habits sub-pages in HQ should link to or embed the fitness app.

### Still open
1. On-device checks: Notion and Gmail open in their apps; Samsung Health deep links (shealth://tracker.* are guesses); widget look; Health Connect carbs/fat; drag handle feel; background refresh timing.
2. Notes page in Notion still exists (trash was denied): Mahesh to delete by hand.
3. Deferred: desktop/bookmarkable version of HQ (saved in Notion T A S K S, Park lane). Plan: private artifact reading Notion/Calendar/Gmail live, phone app writing a health snapshot to Notion. Note the Notion API blocks browser CORS.
4. vidIQ list-connected-accounts tool bug (vidIQ side, optional report). Old HQ artifact and Wix site to retire only when Mahesh says.
5. Notion areas not yet reworked: CIMA, Finances, Fitness, Goals, Travel (Wanderlog), Habits.
6. Unused settings: water reading, distance and currency. Sub-page rendering does not expand nested blocks.

## 12. 11 Nov 2026 (evening): HQ Fit link, audit, tablet, About (runs 16-19)

- HQ reads HQ Fit's provider (`FitSrc` in Sources.kt, source "HQ Fit" in diagnostics). Today's kcal, macros and weight come from HQ Fit when it answers (`FitSrc.overlay`), so nothing is counted twice; targets and the step goal follow HQ Fit (HQ settings are the fallback). Health tab card "HQ Fit": today's workout, week count, water, Sunday check-in ticks; tap opens HQ Fit. Details: `claude/hq-fit-link.md`.
- HQ declares `uk.woozy.fit.permission.READ_SUMMARY` itself as well as using it (same key), so the install order of the two apps no longer matters.
- No activity restart on rotation or resizing (`configChanges`).
- Long press no longer also taps the button under the finger.
- Tablet: at 840 dp and wider, card tabs show two columns (one while rearranging); pages capped at 1280 dp, Notion sub-pages and Settings at 760 dp, centred.
- Settings > About (always open): Created by Woozypictures, App version, Instagram / YouTube / X.
- Debug-only demo data (`app/src/debug/.../Demo.kt`, `--ez demo true`) and `.github/workflows/screens.yml` + `ci/screens.sh`: push any commit to branch `screens` to get emulator screenshots of HQ and HQ Fit (phone, Tab S9 Ultra landscape, dark, portrait) on branch `screens-out`.
- Data map artifact: https://claude.ai/artifact/6GuK6qLaVPev8rKdncMtBt
- Branches `iconpack-ci` and `iconpack-out` in this repo were temporary (icon pack 2.3 compile check); they now hold only a note. Delete them on GitHub (the session proxy cannot delete branches).
- Icon pack 2.3 (source ZIP given to Mahesh): icons for HQ and HQ Fit, About panel with the links, tablet grid. Must be signed with the Woozypictures release keystore (alias woozypictures-release) using BUILD_APK_WINDOWS.ps1; Claude never has that key.

## 13. History overlay (11 Nov 2026)
HQ Fit's provider also answers `/history` (date, kcal, protein_g, version, last 30 days, only days with diary entries) and `/weights` (weight_at_ms, weight_kg, version). HQ reads them when it refreshes its 30-day history (`FitSrc.readHistory`) and `FitSrc.overlayHistory` replaces Health Connect kcal/protein for those days and Health Connect weights from HQ Fit's first reading onwards. Days HQ Fit has no entries for, and today, are left as Health Connect gave them. Today's `/today` row and version 1 are unchanged. Older HQ Fit without these paths: the read returns nothing and HQ keeps the Health Connect values.

## 14. 12 Nov 2026 (00:20): see Project doc `claude/handover-12-nov.md`
Profile picture circle in the header (tap choose, long-press remove), v0.22. History overlay is section 13. Outstanding list and plans are in the Project handover.

## 15. 12 Nov 2026 (evening): profile picture = Notion page icon
The picture is no longer chosen in the app. Every refresh `NotionSrc.pageIcon` reads the icon of the DASHBOARD page (`Avatar.DASHBOARD_PAGE`); `Avatar.sync` downloads it only when the icon's stable id (file link without its signature) changes, centre-crops to 384 px and stores `avatar.jpg`. Emoji or no icon removes the picture (initial shown). A failure appears as "Profile picture" in Settings > Advanced and keeps the old picture. HQ shares the file with HQ Fit through `AvatarProvider` (`content://uk.woozy.hq.avatar/avatar`, signature permission `uk.woozy.hq.permission.READ_AVATAR`, declared by both apps). Choose/Remove photo removed from Settings. NOT tested on a phone.

## 16. 16 Nov 2026: in line with Woozy Fit (GymMane round)
- Backup branch `backup/pre-gymmane` (pre-change state).
- Settings: search field (matches page names + hidden keywords in `SETTING_PAGES`), grouped list (Your app / Home and extras / You and targets / Data and help), round back button with big title that shrinks into a small centred one on scroll (local NestedScrollConnection). `Section()` now only draws the open page.
- Home cards page: live mini preview of Home at the top.
- Battery question in MainActivity is now a ModalBottomSheet (Allow pill / Not now), no centre pop-ups left. HQ has no dropdown menus.
- CI run 93 green.
- 16 Nov (later): Settings list uses Fit's exact parts (outlined search, icon rows with chevrons, Fit page names; material-icons-extended added). Phone widget: 26dp corners, tall layout (two-line task, "Then:" next task, two events), events under way show "Now". Health: Muscle map card reading content://uk.woozy.fit.summary/muscles (`HqMuscles.kt`). CI 94-96 green.

## 20. 5 Dec 2026: tablet sidebar, desktop parity, audit (runs 101-105)
- Tablet (840 dp+): `HqSidebar.kt` left glass sidebar replaces the pill. It is an icon rail; the hamburger opens labels and sub-pages. Its state is saved in prefs `hq_ui/side_open`. Cards use 3 columns when there is 1,100 dp beside the menu. The emulator could not tap the hamburger; not checked on the tablet.
- `HealthShare.push` now adds `ui` (theme, appearance, name) to the HQ Health page JSON. The desktop follows it unless a scheme is picked in its own Settings.
- Desktop artifact (version 1796507024-7ea0) mirrors the tablet:
  - same sidebar and pill under 840 px; same header and section style
  - Google Sans served as artifact files, and all 22 schemes taken from Theme.kt
  - tabs Home, Life, Health, Career, Create, with Notion sub-pages read live
  - Fitness, Nutrition and Body under Health
- Audit:
  - No secrets in either repo's history; no key files tracked.
  - allowBackup=false in both apps. Providers use signature permissions. Exported: launcher, Health Connect rationale alias, widget receivers, providers.
  - The widgets repo is public (GitHub Pages) and holds only town-level weather coordinates.
  - **hq and hq-fit are PUBLIC on GitHub:** Mahesh to switch both to private. Claude cannot change repo settings.

- 5 Dec (late): shared look. UiSync.kt (HQ) and ThemeSettings.uiAt/applyShared (Fit) keep the colour scheme and appearance the same in HQ, Woozy Fit and the desktop; newest change wins. HQ compares with Fit on every refresh (provider ui_get/ui_set) and takes desktop `ui.set` ops from the HQ Fit Inbox (Fit records them in desk_apply). HQ sends the snapshot straight away when the look changes. CI: HQ 107, Fit 180 green. NOT checked on a phone.

## 5 Dec 2026, late: desktop is now HQ
- Desktop artifact (version 1796510531-e8ee) draws HQ's own cards from the mirror HQ writes to the HQ Health page: Home (order, hidden and wide rules), Life, Health, Career, Create, sub-pages, and the full Settings page (same sections and controls).
- Settings changes on the desktop queue `cfg.set`; the look queues `ui.set`; the profile picture queues `avatar.set`. Newest change wins.
- Workouts, Food and Body sit under Health as the desktop extras.
- Sidebar focus ring removed. Favicon is HQ's four tiles (claude.ai's own tab icon can only be a generic word, so it stays generic).
- Checked: CI green (HQ run 109, Fit run 182); desktop rendered in a local browser with sample data on every tab, Settings, a sub-page and a narrow window; no console errors; no em-dashes.
- Not checked: on device or with live data; settings, look and picture round trips through the phone; the Food and Workouts pages are not yet restyled as Cronometer and Everfit desktop layouts.
- Later the same night (desktop version 1796511480-e58e):
  - Health > Workouts is now Everfit-style: a library of routines on the left (searchable, drag onto a day), a two-week training calendar with exercise previews, totals across the top and a history table.
  - Health > Food is now Cronometer-style: a diary table with meal subtotals and a daily total, plus energy summary, targets, calories split and water on the right.
  - A refresh button sits next to the picture. The R key also refreshes.
  - The tab icon is Grid.
  - The desktop also reads the Health page format from HQ builds before v0.109, so the cards fill in before the phone updates.
  - Checked: rendered in light and dark with sample data, and with the older format; no console errors.
  - Not checked: live data, and drag and drop by hand.
- Sidebar spacing matched between HQ (HqSidebar.kt) and the desktop: sub-pages sit 6 dp clear of the selected tab row and 2 dp apart, with a 54 dp icon column. The desktop's hamburger no longer shows a focus outline after a click. Woozy Fit has no sidebar (phone only), so nothing changed there.
- The sidebar is now a floating glass pill like the phone's nav, in HQ and on the desktop: as tall as its rows, centred on the left edge, 32 dp corners, and a thin line above Settings. On the desktop the glass also has the grain and top sheen that Modifier.glass draws. Checked: desktop rendered closed and open. Not checked: HQ on a tablet.
- Reverted the short sidebar: it is full height again in HQ and on the desktop, as Mahesh prefers. The desktop keeps the glass grain and top sheen.
- Width: content now fills the space beside the sidebar, up to 1600 dp and then centred, in HQ and on the desktop. Before, it stopped at 1280 (760 on sub-pages), which left empty space on the right of a wide screen. On wide screens Notion sub-pages are two columns: the page's own cards and tasks on the left, its pages and notes on the right. Settings is one centred column, 860 wide. Checked: desktop at 1837 px wide. Not checked: HQ on a tablet.

## Design audit fixes, 6 Dec 2026 (packs A to G)

Done in HQ, Woozy Fit and the desktop artifact in one session, from the audit in the DASHBOARD project (claude/design-audit-6-dec.md).

- A. Data safety: Undo on deletes in Fit (food, weigh-ins, routine exercises, water). Repeating foods can be deleted for one day or stopped; a deleted repeat no longer comes back (skip markers, no schema change). The desktop's food delete sends the same op with Undo.
- B. Honest messages: refresh in both apps says which source failed instead of always "Refreshed". HQ settings save when you finish a field and show "Saved". The + menu workout item opens the preview, never starts a workout.
- C. House rules: every plain tap in both apps ticks with no ripple (`tickable`); text buttons are pill buttons; nothing below 12 sp (12 px on the desktop) except GlassNav labels; emoji icons and pep lines removed; hard-coded red replaced by the scheme's warn colour.
- D. Signposting: chevron after section titles that open a page (HQ and desktop); the false drag handle on Fit's plan cards removed; the dead water task now opens the diary.
- E. Access: selected state on HQ choices and aria-pressed on the desktop; Move up/down for Home order (TalkBack actions in HQ, buttons on the desktop); desktop main landmark, Space and Enter on link rows, Tab kept inside open sheets, names on sidebar icons, visible focus.
- F. Layout: full width up to 1600, two-column sub-pages, settings at 860.
- G. Consistency: "Appearance: Match phone / Light / Dark" in Fit; "Data and connections" everywhere; "Woozy Fit" naming; one-off imports folded under Old imports; the component gallery and dBm figure off user screens; "·" separator.

Checked: CI green for each push; diffs read for logic errors; no em-dashes in added lines; desktop rendered in Playwright with mock data (no script errors, Move up/down reorders, chevrons and pressed states present).
Not checked: nothing was run on a phone or tablet. The emulator screenshot run failed last night and was not re-run.
Left for later: "Opens in" cues on cards that open other apps, day labels on the steps bars, a muscle map key, Delete/Duplicate shown on sets, the tab name as page title, one shared chip component in HQ, chart content descriptions.

### Audit leftovers, 6 Dec 2026 (evening)

- "Opens in" text cues dropped on purpose: Mahesh removed "Open in Notion" style text earlier because it read as AI-written. Chevrons stay icon only.
- HQ has one chip (`HqChip` in Chip.kt), the same size as Fit's: sub-page chips, event range, weekly span and settings chips all use it.
- Non-Home tabs show the date on the small line and the tab name as the title (HQ and desktop).
- Steps bars have day letters (week) or week-start dates (month) and a spoken summary (HQ and desktop).
- Muscle map has a shading key in all three; the drawing is hidden from screen readers because the lines under it say the same.
- Heads up items carry an icon as well as colour (HQ and desktop).
- Fit: Duplicate set and Delete set are in the long-press menu and offered to screen readers, not only on swipe. Fit's charts have spoken summaries.
- Screenshot workflow: waits for the emulator to settle, hides system error dialogs, logs why a tap misses, and no longer commits build files to screens-out.

Checked: CI green for both apps; desktop rendered in Playwright (no script errors, day labels, key and title present).
Not checked: no phone or tablet test.
- Found by the emulator screenshots and fixed: HQ's Home on a tablet left a column empty when cards had nothing to show. Cards now go in the shortest column and empty ones take no slot (Masonry.kt).
- Rest-day lines are plain ("Nothing to lift today"); no emoji around workout or section names. Empty-state pictures in Fit still use emoji on purpose.
- Both profile buttons read as "Settings" to screen readers.
- Still open, found by the screenshots: Woozy Fit on a tablet (840 dp and wider) still uses the bottom pill, not the left sidebar that CLAUDE.md asks for. Not started; needs a decision.

### Last audit items, 6 Dec 2026 (night)

- Woozy Fit has the left glass sidebar at 840 dp and wider (GlassSidebar.kt in the design system, ported from HQ's HqSidebar.kt). Phones keep the pill. Hidden during a running workout. Add sits under the tabs, Settings at the bottom.
- Sidebar highlight fixed in both apps: rows were measured against their own wrapper, so every row read 0 and the highlight never left the first tab. Checked in the emulator screenshots.
- Workout: swiping past the last section always asks before finishing; Mark all complete and Mark all supersets show "N sets ticked" with Undo. Not run on a device; no real workout started.
- Scanner: after logging, returns to the Diary even when opened from + on another tab.
- Rearrange page: screen readers get "Move to the day before" and "Move to the day after".
- Fit's wide Home uses the same shortest-column layout as HQ.
- Icons: Recipe has its own icon; Report and Exercise library no longer share one.
- HQ and desktop rows that open something show a chevron. Desktop: Settings search has a clear button; Pages rows use the chevron icon instead of ">".

Checked: CI green; desktop in Playwright; emulator screenshots (62 screens, phone and tablet).
Not checked: anything on a real phone or tablet.

## Desktop: rearrange cards, 6 Dec 2026 (late)
- Desktop now matches the app: hold a card for half a second to rearrange that tab (Home, Life, Health, Career, Create). One column, a handle on each card, Done pill; Escape also finishes. Arrow keys on a handle move the card.
- The order is saved as the same homeOrder / tabOrder settings and sent through the Inbox (cfg.set). HQ adopts it on its next Inbox read (newest change wins). HQ's own changes reach the desktop in the next mirror push. No app change was needed.
- Checked: Playwright on the desktop build (hold, drag, keys, Done, Escape, hidden cards keep their slots, no console errors). Not checked: the round trip through Notion to a real phone.

## Rearranging keeps the columns, 6 Dec 2026 (late)
- On tablet and desktop, rearranging no longer switches to one column. The handle drags a card anywhere; it swaps with the card under its centre and the others glide. Shared GridDrag in Rearrange.kt (HQ and Fit), the same logic in the desktop's glue.js.
- Checked: CI build, desktop in Playwright (drag across columns, order saved). Not checked on a real phone or tablet.

## Desktop refresh flash, 6 Dec 2026 (late)
- Bug: on Refresh the desktop drew a copy of the HQ Health page saved in the browser on 5 Dec (old layout and settings), then the live one. The saved copy never updated because a removed health panel made the post-update step throw before saving.
- Fixed: missing panels are skipped; a refresh no longer redraws from the saved copy; a copy that can't be saved (storage full) removes the old one instead of leaving it.
- Checked in Playwright with an old copy planted: one layout throughout the refresh, and the saved copy updates. Not checked in your browser.

## Muscle map redrawn, 6 Dec 2026 (late)
- Muscle shapes over a body outline, with a thin gap between muscles. BodyShapes.kt is identical in both apps apart from the package line; the desktop has the same path data. All made by hq/tools/body_shapes.py: change the shapes there and regenerate all three.
- Checked: CI build, desktop light and dark in Playwright. Not checked on a real phone or tablet.

## 7 Dec 2026 (early): instant sync, measurements, photos, vitamins
- Sync on open: HQ runs a full refresh whenever it opens (if over 20 s since the last), pushes settings to Notion 1.5 s after a change, and writes HQ Health whenever it changes (the 10-minute floor is gone). Woozy Fit sends `uk.woozy.hq.action.SYNC` (explicit, to HQ only) on start and stop, at most every 15 s; HQ's `SyncReceiver` (needs Fit's signature permission, which Fit now also uses) queues a one-off refresh 2 s later (`RefreshWorker.now`, REPLACE).
- Fit schema 10 (auto migration 9 to 10, 10.json committed from CI): `measurement` (cm per part) and `progress_photo` (JPEG up to ~1,440 px and under 900 KB plus a 320 px thumb, inside the encrypted DB, so in backups; never exported). Screens: Progress > Body card, Measurements, Progress photos (camera via a private FileProvider cache file deleted after saving, or gallery). Sunday check-in: metrics and photo open their screens and tick themselves on save. CSV export: measurements.
- Vitamins and minerals: Fit already had about 40 nutrients from CoFID. New seed part `micro_rni` adds UK RNIs for men 19-50 (British Nutrition Foundation table), fibre 30 g, sodium 2,400 mg max, saturated fat 30 g max, only where no target exists. DeskSync exports `nutrition.totals` (all nutrients per day, 14 days), `nutrition.microTargets`, and `body.measures`; new ops `measure.add`, `measure.delete`.
- Desktop: Body > Measurements (add, recent, delete), Food > Vitamins and minerals.
- Checked: CI green for both; desktop in Playwright with sample data; emulator screenshots of the new Fit screens (see screens-out). Not checked on a real phone: camera capture, the sync ping between the apps, photo size limits.

## 7 Dec 2026: plan cards (items 1 to 9 from the reels)
- New in HQ (phone and tablet) and the desktop: Today's one thing, This week board (priorities, day themes, workouts, events, tasks due, dinner), Improving or slipping (last 3 months against the 3 before), Money day checklist, Year plan with goals, How your posts are doing, Trending in your niche with Save as idea, pipeline stage counts. Settings > Plans edits all of it; it syncs through cfg.plan.
- New in Fit: Dinners this week on the Food diary, with one-tap Log for recipes. HQ and the desktop read it through the "plan" export; the desktop writes dinner.set and dinner.log through the Inbox.
- Scheduled tasks updated: Metricool now writes posts, consistency, best_day, top_fix and monthly; the morning task writes one_thing and trending and files saved ideas into Notion Ideas with Status Idea.
- Checked: Fit and HQ CI builds green; desktop JS syntax; desktop cards, checklist tick, dinner edit and Settings > Plans in Playwright against mock data (light theme); no em-dashes in the built page.
- Not checked: nothing on a real device or the emulator for this batch; the new feed keys stay empty until the 06:14 and 06:43 runs on 8 Dec.

## 7 Dec 2026 (late): Food page and food lists
- Desktop Food page now follows Cronometer: diary on top with groups that fold, then Energy summary, Targets and Calories from, then every nutrient (General, Carbohydrates, Lipids, Vitamins, Minerals) with bars and nutrient balances. Clicking a diary row shows that food's numbers; clicking elsewhere or Esc goes back to the day. Clicking outside Log food closes it. Picking a food in Log food shows every nutrient for the amount.
- Food lists: USDA FoodData Central (Foundation, SR Legacy, survey; 13,341 foods) and Open Food Facts UK (80,118 products scanned at least once; kcal fields holding kJ fixed or dropped). Built from Mahesh's own downloads with tools/fooddb. Fit loads them once in the background after the database opens; the desktop loads usda.txt and offuk.txt.
- Fit now sends every nutrient per diary entry to the desktop (was macros only).
- Checked: Fit CI green; desktop JS syntax; Playwright on mock data for folding, row selection, clicking off, closing Log food from outside, USDA and UK product search.
- Not checked: on a phone. The first open after updating Fit loads about 93,000 foods in the background, which may take a little while before they show in search.

## 7 Dec 2026 (night): food sources, Food page polish
- New food lists: Canadian Nutrient File 2015 (5,689), NEVO 2025/9.0 (2,328), AFCD Release 3 (1,588), and 19,532 USDA branded foods from brands also sold in the UK. Sources credited in app/src/main/assets/licenses/FOOD-DATA-SOURCES.txt and tools/fooddb/README.md. NCCDB, Cronometer's CFCD and Nutritionix are paid or private; IFCDB has no public download.
- Desktop Add food: Cronometer layout (search, All / Yours / Common foods / Brands, one table, picked food panel). Saved meals show under Yours.
- Desktop diary: no row buttons; click, Ctrl/Cmd click and Shift click select; right-click menu: view or edit, repeat every day, copy to today, copy, paste, create recipe, create meal, delete (Delete key too).
- Fit ops added: food.repeat, recipe.create, meal.save (meals kept in meta saved_meals and exported as nutrition.meals). Your foods now export full nutrients.
- Desktop renders now patch the page in place (setHTML in hq.js) instead of redrawing, so rings and cards do not replay on every click.
- Title shows the page (Overview, Fitness...) when the menu is open, in HQ and the desktop.
- Checked: Fit and HQ CI green; desktop JS syntax; Playwright on mock data for selection, menu actions, meal save and pick, edit dialog, delete, search across the new lists.
- Not checked: on a phone or tablet. Saved meals can only be made and used on the desktop so far; the phone does not show them yet.

## 8 Dec 2026: Create planner, Posts audit and content cards (from the command centre review)
- Notion Ideas database gained Hook, Other hooks, Priority, Platforms, Notes, Links, Script, Caption, Shots and Filming date, and a Filmed stage. Script is three parts (Hook, Main, Call to action) with on-screen text in [square brackets]; Shots is one per line, filmed ones start with "x ".
- New Create pages in HQ (phone and tablet) and the desktop: Ideas (quick add, search, stage and priority filters, side panel on tablet and desktop, sheet on phone), Develop (hook, script parts, word count, on-screen text, caption), Film (tracker Need to film, Filmed, Editing, Posted; shot list beside the script; filming and posting days), Calendar (month, board, list) and Posts (search, platform filter, sort, per-post audit against your average). HQ writes Ideas with its own Notion token (IdeasSrc in Sources.kt); the desktop writes through the Notion connector outbox.
- New Create cards: weekly headline, biggest changes this week (Mondays), what's working and what's not, views by day, best day to post (bars). Trending: hashtag pause (tap a tag, or Settings > Plans; kept in cfg.plan.paused), 7/30/90 day figures, creators to watch.
- Desktop search (Ctrl+K) now also finds pages, ideas, posts and foods.
- Section, Panel, Muted, Pill and Segments moved from MainActivity to Blocks.kt so Create.kt can share them.
- Scheduled tasks: Metricool writes all_posts, by_weekday, working, not_working, headline and daily. The morning task skips paused hashtags, adds w7/w30/w90 and creators, flags filming days, lists Filmed videos, and writes week_changes on Mondays.
- Checked: HQ CI green; desktop JS syntax; desktop Create overview, all five pages, calendar views and search in Playwright on mock data; Notion property write formats tested on the template row and put back.
- Not checked: on a phone or tablet. The new feed keys stay empty until the 06:14 and 06:43 runs on 9 Dec. Writes from the planner have not been tried against the live database from the apps.

## 8 Dec 2026 (late): fixes from a real workout
- Workout: no "Next:" or "N sets ticked / Undo" pop-ups (set deleted still offers Undo). Header shows only the progress bar, not "16 of 22 sets". The "Today 100 kg x 11, same weight, one more rep" line and its Use button are gone. Add warm-up is an icon in the tool row and in the three-dot menu.
- Keypad: tapping anywhere that is not a weight or reps box closes it.
- Rest notification: "Rest" with the countdown, then one line with the next exercise and its load.
- Finish screen: the blue header scrolls away; time and stats first, then the record card with each record inside it, then sleep and energy (no helper text), then the rating. No workout details, no Save as a workout. Edit sets and Done side by side.
- Training: swipe the week strip or use the arrows to go back 12 weeks (or ahead 10). Rearrange shows missed workouts from the last 14 days above today, so one can be dragged to today or later; nothing moves into the past.
- History: no month totals row; each workout card shows only its date, name and summary line.
- Sync pill: just the dot and how long ago (tap still syncs).
- Dinners this week taken out of Fit, HQ's week board and the desktop for now. The data and ops stay. Parked as a Notion task for meal prep.
- Checked: Fit and HQ CI; desktop JS syntax and Playwright. Not checked on the phone. No workout started to test.

## 9 Dec 2026: Home day view (from the planner reel)
- Home on HQ (phone and tablet) and the desktop now opens with a day hero: a ring split by part, "X of Y done", and Workout, Food and water, and Habits counts. Below it, a week strip with a ring per day (arrows go back or forward a week; tap a day to see it).
- New Home cards, first in the default order and added to the front of saved orders: Day schedule (calendar events plus the planned workout), Trackers (water glasses, food, protein, steps; always today), Habits (tick per day, dots for the last 7 days).
- Habits live in cfg.plan.habits {items, done{date: [text]}} and sync like other settings; edit them in Settings > Plans. Defaults come from the old Notion H A B I T S columns that Fit does not already track.
- Fit's plan export adds last week's workouts, done_on (days with a logged session), days {date: {k, w}} for food and water, and water_target.
- Checked: HQ and Fit CI; desktop JS syntax; Playwright on mock data (wide and phone widths, ticking a habit, picking a day). Not checked on the phone or tablet.
- Watch: the Notion workspace hit its SQL query allowance tonight. The desktop's live Notion reads use that allowance too.

## 9 Dec 2026 (afternoon): menu counts and one change for the week
- Menu counts on the tablet sidebar (HQ and Fit's shared sidebar, new badge parameter) and the desktop: Home = tasks due today or overdue; Life > Apartment = renewals due in 30 days; Health = today's workout not done yet; Career > CIMA = exams where revision should have started; Create > Develop = ideas in Scripting, Create > Film = ideas in Filming. A tab shows its pages' counts while they are folded. The phone pill has no counts.
- HQ loads the Ideas list once in the background so the Create counts show before Create is opened.
- Morning task writes next_change {text, why} on Mondays; the "Biggest changes this week" card shows it at the top in a dark box.
- Skipped on purpose (Mahesh's call): evening check-in, life wheel score, weekly review page, Waiting on you page, hours tile.
- Checked: desktop JS syntax and Playwright on mock data (badges open and closed, next change box). CI below. Not checked on the tablet.

## 9 Dec 2026 (evening): pill drag and top fade
- GlassNav.kt matches Fit again: drag across the pill to change tab, springier icon pop, softer top fade. HQ keeps its own tabs.
- Checked: CI green, diff read. Not checked on a phone.

## 9 Dec 2026 (late night): motion parity with Fit
- Cards rise in on first view and scroll away at the top; numbers roll (RollingT) and roll up from zero on first view; tabs slide on a spring instead of a crossfade. Desktop cards rise in on page change.
- Checked: CI green, diff read. Not checked on a phone.

## 9 Dec 2026 (late): GymMane liquid capsule, dots, shimmer
- Tab capsule moves like GymMane's liquid pill: leading edge overshoots, trailing edge eases, pinches mid-move (460 ms); grows, brightens and casts a shadow while dragged.
- Dotted page background (26 dp grid, muted at 18%) in Fit, HQ and the desktop.
- Loading placeholders shimmer (a band of light sweeps across).
- Checked: CI green, diff read. Not checked on a phone.

## 9 Dec 2026 (night): topo background, held bubble
- Page background is now topographic contour lines (marching squares on a smooth made-up landscape, muted at 16%, cached per screen size) in place of dots; desktop draws the same as an SVG.
- Held tab bubble: no shadow or darker fill (they showed through as grey blocks); it grows with a white sheen and rim instead.
- Checked: CI green, diff read. Not checked on a phone.
- Topo lines now use the Willpowered site recipe (value noise, 3 octaves, scale 0.0028, 14 dp cells, levels 0.22 to 0.8 every 0.034, 0.9 dp lines) in the accent colour at 14%; desktop too.

## 10 Dec 2026: parity with Fit (from the live GymMane check)
- Settings slides in over the tabs and the pill leaves with them; it drops back on the way out.
- Small centred title bar (date on Home, page name elsewhere) slides in once the header scrolls off.
- Checked: CI green, diff read. Not checked on a phone.

## 10 Dec 2026: background and toggles, parity with Fit
- GlassNav.kt recopied from Fit: lighter topo (0.07) that fades down the screen and drifts slowly, off with reduce motion.
- TabTopBar: solid page colour behind the title, short fade below. scrollAway no longer moves cards down.
- Settings options with up to three choices use DragSegments: tap or hold and slide, ticking per segment.
- Desktop republished: topo at 0.07, fading down, slow drift unless reduced motion is set.
- Checked: CI green, diff read. Not checked on a device.

## 10 Dec 2026 (early): parity with Fit
- GlassNav.kt recopied: topEdgeFade and topo ease in and out instead of snapping; topo alpha param. Topo back up to 0.12.
- Desktop topo back up to 0.12, reaching half way down.
- Checked: CI, diff read. Not checked on a device.

## 10 Dec 2026 (late morning): parity with Fit
- GlassNav.kt recopied: topo over the whole background, fading towards the bottom.
- Pill: the capsule moves on tap and the tab switches 150 ms later, as in Fit.
- Desktop topo now full height with the same fade. Republished.
- Checked: CI green, diff read. Not checked on a device.

## 10 Dec 2026 (evening): navigation upgrade, parity with Fit
- GlassNav.kt recopied (outlined and filled icons, badge dots, hold for shortcuts, reselect). HqSidebar shows the filled icon when picked and a dot for badges.
- Tap the tab you are on: out of a section back to the whole tab, else scroll to the top.
- Badge dots on the pill come from the existing navBadges counts (the same counts the sidebar shows).
- Hold a tab: its sections (first four); Home offers Refresh and Settings.
- Predictive back: manifest flag on; Settings shrinks and slides a touch with the swipe (PredictiveBackHandler), and settles back if you let go early.
- Desktop: clicking the tab you are on scrolls to the top (smooth unless reduced motion); outlined icons for tabs not picked. Republished.
- Checked: CI green, diff read. Not checked on a device.

## 10 Dec 2026 (night): moving a card crashed HQ
- Cause: dropping a card ran its spring back (GridDrag.settle, Compose animate) in lifecycleScope, which has no frame clock, so it threw IllegalStateException ("A MonotonicFrameClock is not available") on every drop. Now launched on AndroidUiDispatcher.Main.
- Also fixed while there: the drag handler read the tab's cards from its first frame (now rememberUpdatedState); grid keys are tab:card, since Home and Health both have "tasks"; index guards before a swap; Settings' Home cards list is keyed per card, so a drag in it no longer stops after the first swap.
- New: TalkBack actions on every card: Rearrange cards, then Move up and Move down.
- New regression test app/src/test/.../RearrangeTest.kt (Robolectric, Compose UI test, phone and tablet sizes): opens HQ, starts rearranging on every tab, drags handles down, up and across, and uses the TalkBack moves. CI now runs :app:testDebugUnitTest before the release build. It reproduced the crash before the fix and passes after.
- ci/repro.sh and the repro workflow (emulator) were tried first; the emulator went offline on start, so the Robolectric test is the one to rely on.
- Checked: CI green with both tests passing. Not checked on a device.

## 11 Dec 2026: navigation parity with Woozy Fit
- Tab changes use Fit's GymMane page change (old page out in about 110 ms while shrinking, new one in from a small sideways shift and a 3% zoom); sections rise in the same way; Settings rises and drops. pageEnter and pageExit in Theme.kt, same numbers as HqFitRoot.
- Each tab keeps its own scroll, so going back to a tab lands where you left it (Fit's rememberKeptScroll). A section opens at its top.
- GlassNav.kt recopied: two-layer moving topo, the toast is now the solid panel the menus use, menu shadow no longer cut off.
- Desktop: the same page change in CSS, each tab keeps its scroll, the moving topo, the new toast. Republished (owner only).
- Checked: CI green including RearrangeTest, diff read. Not checked on a device.

## 11 Dec 2026 (afternoon): topo that reshapes
- GlassNav recopied: one set of topo lines recomputed from a slowly warped landscape, so they reshape instead of drifting. Desktop matches and is republished (owner only).
- Checked: CI green, diff read. Not checked on a device.

## 15 Dec 2026: fix list round 1 (FIXES.md)
- Countdowns now come from the calendar: the next 5 all-day events, chores and reminders left out, names cut to about 14 letters (Notion only as a fallback). After each refresh HQ sends them to KWGT: $br(hq, cd1_name)$, $br(hq, cd1_days)$, $br(hq, cd1_date)$ up to cd5, plus $br(hq, cd_count)$.
- Sidebar title WOOZY HQ (app and desktop). Phones stay portrait. Done pill for card editing placed against the window.
- Checked: CI build, diff read. Not checked on a device; KWGT receiving the variables not tested.

## 15 Dec 2026: round 2
- Countdown names are one word: Date w Antonia is Date, Avengers: Doomsday is Doom, Watch Tour / Echo Team Day is Watch. A glued "DatewAntonia" also gives Date. "short: X" in the event description overrides.
- Bank and Moneyhub hints no longer show under Connect to unlock (app and desktop).
- Apartment page in HQ and on the desktop, built from Apartment_Dashboard_v21 in Drive (no Excel came through as an attachment). Edits save to the Notion page "HQ Apartment model".
- Pull to refresh in both apps is now a small glass button with a ring that fills as you pull.
- Fit: pause, "Still going?" card after 3 h, live record toast, medal sheet after a workout, "What you did" card with Copy as text, preview rows open How to, missed banner opens that workout, Eaten ring, water task scrolls to Water.
- Desktop published (version 1797352001-c1b4).
- Inspiration for usable pages: rebeccabuilds 2027 picks life areas and turns each into a goal, a cadence (daily or weekly) and one task for today, with a month of sticky notes. pebbleplanner.app gave nothing readable without running it.
- Checked: CI green on both repos up to 04d7162 / e137c0e, diffs read, name rule run against the real titles. Not checked on a device; KWGT not retested.

## 15 Dec 2026: round 3
- HQ and desktop: Portfolios page (total, one card per account with a line chart once there are two monthly values, Update adds a row dated today in Notion). Square bars are rounded and fill in smoothly. Cards stay in the column you put them in. Archive sub-page and parked build lines removed. Desktop Health > Workouts calendar days are tall again (a nutrition calendar style had shrunk them).
- HQ Health: Progress photos card, the first and newest photo of each pose, read from Woozy Fit through the signature-protected provider. Photos stay on the phone; the desktop does not get them.
- Fit: empty workout (hold Train or the + menu), steps sheet with the week, weekly goal "x of y days" on Home, past empty day sheet (trained, rest, ill, away), history cards list exercises and best sets, Edit workout steppers in m:ss, "Moved to" toast with Undo, tidy swap labels, recovery key Copy and Save, keyboard Done confirms, Edit profile opens once after setup.
- Still open: C8 profile black screen (steps needed), C6 counters while editing, D7, D10, D11 (usable pages next).
- Checked: CI, diffs read, desktop script syntax. Not checked on a device; Phone Link was not available this round.

## 15 Dec 2026: round 4 (FIXES.md complete)
- Usable pages: every Notion page is drawn inside HQ and the desktop (Archive.kt TreePage, arch.js). Tick to-dos, hold a line to change or delete it (double-click on the desktop), + Add a note or to-do, toggles stay closed until tapped, secret toggles hidden until Show. Databases list their entries. Notion links open in an in-app viewer. No "Open in Notion" pills left. Archive is back in Life.
- Reading page (Reading.kt, read.js): quote, challenge shelf, reading now with +1 chapter, books by status, authors, add a book, 3D book sheet with status, stars and chapters.
- Life, Health and Career open with four summary tiles. Home Health card holds macros plus steps, sleep and resting heart rate (homeV3 migration hides the old small cards once).
- Done in the header while rearranging cards; rings fill once per launch; pages change without scaling; plurals; page colour behind Settings (C8 guess).
- Sub-tab pill drags like the nav pill (GlassNav.kt, byte-identical in both apps).
- Fit CI retries when the Robolectric jar download fails.
- Desktop published 1797374307-e63e.
- Checked: CI green (HQ 4f8fce7, Fit d71de65), diffs read, desktop script syntax. Phone Link: HQ Settings, Profile and targets, photo picker and back all fine, no black screen seen.
- Not checked on a device: page editing, Reading, summary tiles, Health card, sub-tab drag, header Done, Fit empty workout and new sheets. Reading on the desktop not seen with real data (Notion query limit hit that night).
- Open: C8 black screen needs exact steps if it comes back; C6 "Done still slides" meaning unclear.

## 15 Dec 2026: round 5
- Desktop: Done ends rearranging on the first click (a leftover swallow flag ate the first click). The pill no longer slides on press (centred by margin, not translate). Republished 1797376941-bf15. Checked in local headless Chromium: hold, then one click on Done ends rearranging, pill stays put.
- KWGT: new cd1_link to cd5_link, "content://com.android.calendar/events/<id>" for each calendar countdown (empty for Notion ones). Countdown.url now holds that address; openCountdown opens the event directly and falls back to the old title match.
- C8 closed by Mahesh. KWGT variables confirmed on his phone by Mahesh.
- Checked: CI build, diff read. Not checked on a device: the KWGT tap opening the event.
- Desktop 1797377636-bd73: the date line no longer refreshes (the refresh button and R stay). With the menu closed, sub-pages are one long glass pill like GlassSubTabs: the capsule glides to the picked page, press and slide along it to pick with a tick per label, edges scroll while sliding, a mouse wheel scrolls it. The Notion page, Portfolios and Reading loaders now wait for the connectors instead of throwing before they connect. Checked in local headless Chromium: click glides, slide picks Portfolios, pill hides with the menu open, no script errors. Not seen with live data.
- KWGT: cdN_link is now hq://event/<id>. EventLinkActivity (EventLink.kt, NoDisplay, exported for the hq scheme only) opens the event in Samsung Calendar with its begin and end times, else any calendar app. HQ's countdown tiles use the same CalendarOpen. Mahesh saw the earlier content:// link open Google, not Samsung Calendar. Not checked on the phone.

## 16 Dec 2026: audit tally finished (round 6)
Everything left in the AUDIT_PARITY.md fix tally is built.
- Workout: tap the section name and clock for "This workout" (every exercise with its sets; tap to jump; arrows move it up or down, a superset moves as one, Undo). Haptic tick on each 3-2-1 number and when a rest swipe crosses the skip point (GlassNav, both apps). Deload week shows "Light session" with Train as usual, which brings back the left-out sets and usual weights (Sessions.undoDeload).
- Exercises: the how-to sheet has History, and Edit and Delete for your own exercises (delete is refused while the exercise is in a workout; a rename carries to its logged sets). Edit workout rows have an inline set stepper. Log a workout uses the shared ListSheet.
- Launch: a workout started in the last 12 hours opens straight away, once per launch. "Notifications are off" with Turn on, in the workout and Workout settings. The battery question moved to the end screen of the first workout. Backup's recovery key confirm: keyboard Done saves, mismatch in the warning colour.
- Empty states: Records (Back to Train or Clear search), exercise history (How to do it), History month (Log a workout, Go to this month, Log a past workout).
- Larger: Reduce effects in Appearance (Full or Reduced): still topo, solid glass without blur, pages fade. It is part of the shared look, so HQ, Woozy Fit and the desktop follow each other (ui_get/ui_set carry "reduce", HQ Health ui.reduce, desktop ui.set). My equipment in Workout settings ranks swaps that need other kit last. First step medal (bronze, flag), shown once after first setup; phones that already counted medals count it as seen.
- Already there, checked in code: set type explanations (F4 R16), draining rest fill on the rest card and pill (F5 R1), recovery key gate keyboard padding and warning colour (F1 R7, R8).
- Desktop 1797379366-b73f: Effects option; checked in local headless Chromium (toggle, body class, no blur, queued ui.set). Not seen with live data.
- Checked: CI green (Fit acf480d, HQ 959b832), diffs read, GlassNav still identical apart from the theme lines. Not checked on a device: none of round 6. No workout was started.
- Closed by Mahesh (16 Dec): C8 black screen, KWGT variables and calendar tap, desktop Done button. Next: check rounds 3 to 6 on the phone together, then build the HQ tabs.
- Ideas to consider for the HQ tabs (from the reels and links, not decided yet): energy check-in (Low / Okay / On fire), Carried over with Move all to today plus Next 7 days, life areas to goal / cadence / one task today, richer summary tiles (change chip, 7-bar trend, Updated date), project pages (X of Y, DO FIRST, This week, Add to a week), and smaller ones (Tonight's three, Brain dump, days-until pill). Details in the DASHBOARD project doc claude/handover-15-dec.md.

## 16 Dec (later): round 7
- Widget: under the top priority it now shows "Today 40% . 2 of 5 done" with a thin bar (the Home card's score, same dayParts), replacing "Then: next task". Redraws when a habit is ticked.
- Sub-tab pill (GlassSubTabs) now moves like the nav pill: finger-following capsule, lift, stretch, glow. GlassNav.kt still identical in both apps.
- Smoothness: baseline profile and profileinstaller added to both apps (neither had one); plan JSON is parsed once, not on every redraw. A baseline profile only takes effect after Android next optimises the app (usually overnight on charge).
- Privacy mode (HQ and desktop): eye beside the avatar on Life blurs Flat, Money, Apartment, Portfolios and Finances. Per device, not synced. Fit has no money screens, so nothing there.
- Desktop: card rise cut from 0.56 s plus 0.35 s stagger to 0.3 s plus 0.15 s, no scaling; background contour lines pause during page changes, scrolling and drags.
- Checked: desktop in headless Chromium (no script errors, eye toggles, blur applies, survives reload). Not checked: any of the Android changes on a device, and real GPU smoothness. CI result recorded below once green.
- 16 Dec (round 7b): widget is priority, divider, then Today %, "x of y done" and a blocked bar (events and training removed). Privacy defaults on and blurs only figures (text with a digit) inside money cards, not the cards. Desktop pill is only as wide as its tabs and the capsule follows the finger between tabs, as the nav does. Not checked on a device.

## 16 Dec (night): Apartment page on the phone
The privacy wrapper put every card of Life > Apartment in a Box, which stacks them, so they overlapped. It now lays them out in a column with the page's 20 dp spacing. Checked: CI build, diff read. Not checked on the phone.

## 17 Dec (early): sidebar
- Changed: sidebar panel is only as tall as its contents and centred vertically; beta tag next to WOOZY HQ in the selected tab's colour. Kept in step with Fit's GlassSidebar and the desktop artifact.
- Checked: CI build green. Desktop checked in a browser test.
- Not checked on device: the tablet sidebar.


## 17 Dec: Home after a look at Pebble Planner
Compared HQ's Home with pebbleplanner.app (trial). HQ already had its hero, week strip, schedule, trackers and habits. Added the three things Pebble does better, on the phone, tablet and desktop:
- Areas row under the week strip: Life, Health, Career, Create, each with a one-line status; tap opens the tab.
- Mood (Heavy to Great) and Energy (1 to 5) in Trackers for the chosen day, saved in the plan (plan.checkin), so it syncs with the desktop.
- Empty Schedule and Habits cards say what goes there and offer one button.
Checked: CI build, desktop in a browser at 1400 and 412 px (chips save, cells open their tab). Not checked: the phone or tablet.

## 17 Dec (later): top bar on tablets, Work and Goals in Career
- Tablet (840 dp and wider) and desktop: the left sidebar is gone. GlassTopBar (GlassNav.kt, shared with Fit) puts the name and beta tag, the tab pill and five round buttons on one line: Search (pages, tasks, settings), Quick add (Notion task with area, day and priority), Notifications (Needs you: overdue and due tasks, today's workout, renewals within 30 days, heads-up problems; a dot when there is something), Day or night, Profile (Settings). The tab's pages are underlined tabs below, date on the right. Under 1000 dp the tabs show their names only when picked. Phones are unchanged (floating pill).
- Career > Work (Pebble's Work page): plan for the day from Notion Tasks in Work and CIMA, X of Y done, add with priority (High, Normal, Low go into Notion's Priority), tick done, Carried over with Move all to today, This week with counts per day, Next 7 days, No date with a one-tap day.
- Career > Goals is now HQ's own page: goals with dated steps, progress counted, Active and Done, a link to the Notion Goals page. Stored in the plan (plan.goals), so it syncs with the desktop.
- Notion tasks query now filters to open tasks or tasks due from 14 days ago, includes Park tasks that have a date in the next 14 days, and keeps done ones from that window in doneTasks. New write calls: createTask, setTaskDone, setTaskDue.
- Checked: CI compile, desktop in a browser at 1500 and 412 px (bar, popovers, Work and Goals adding and ticking). Not checked: the tablet, the phone, or real Notion writes from the app.

## 17 Dec morning: Fit's motion in HQ
- Home and tab cards now rise in one after another and shrink and fade as they scroll off the top, the same as Fit's card grid (riseIn and scrollAway on each card in Draggable; a Section inside a card skips its own copy via LocalInCardGrid).
- Tappable cards (glance tiles, summary tiles, Apartment tiles) shrink to 0.97 on press (pressable), as Fit's HqCard does, instead of only ticking.
- Desktop: cards fade and shrink as they leave the top (CSS scroll-driven animation; browsers without it keep the plain scroll). Press and rise were already there.
- Checked: CI, desktop in a browser. Not checked: on the phone or tablet.

## 18 Dec, evening: top bar and Settings layout
- Top bar (both apps): name is larger, beta tag removed, the highlight in the tab pill and sub-page pill now slides on a spring. HQ: Home tab is back in the pill and there is a Refresh button beside notifications. Fit already had Today in its pill and has no refresh button.
- HQ Settings at 840 dp and wider: back arrow beside the title, menu on the left in the desktop's order (Profile; Home, Plans; Notifications, Appearance; Data and connections, About), cards in two columns for Appearance and Profile. Phones keep the list.
- Checked: CI build green on both. Not checked: any of it on a device or tablet; the slide animation on a real screen.


- HQ also now has: Sections and menu (start page, hide pages), Trash (restore notes from the last 30 days), Account and sync (Drive sign in, sync notes), Text size, quick add Task or Note, and a profile menu (Settings, Account and sync). CI green at the Fix Cloud icon import commit. Not checked on a device.

## 18 Dec late: Settings in Pebble's proportions (checked and not checked)
- Cards: 28 corner radius, 22 padding, 16 gaps, 20 bold titles, 15 row labels, menu 330 wide, page title 40. Pages with two cards or fewer use one column, others two equal columns.
- HQ and desktop: Quiet hours and Morning summary added to Notifications. Saved only, nothing sends yet.
- Fit: Account and sync (Drive sign-in) and Sections and menu (open on a tab) added. Hiding tabs in Fit is not built.
- Checked: desktop at 1920 wide in a browser with mock data, CI build green. Not checked: any phone or tablet.

## 18 Dec night: Settings in Pebble's structure, Home hero
- Profile now holds How to address you, Time zone, Language, First day of the week, Time format, Date format, Units, Currency and Birthday (moved out of Appearance and Data). HQ and desktop only. Fit has no region settings of its own, so none were added.
- Appearance is Theme and Colour scheme only.
- Data (was Data and connections) holds Export, Trash, Storage, Refresh and Notion. The separate Trash page is gone.
- Sections and menu: Groups and pages, Start page, Bottom bar on phone (a read-only list; the bar is not configurable).
- About: Woozy HQ (version, links), What's new, Sources (one line each), Tools.
- Home: on tablet and desktop the greeting is one wide card with the date and three counts (tasks open, steps, habits). Fit has no greeting, so nothing changed there.
- Checked: desktop in Playwright at 1920 px with mock data, CI green for HQ. Not checked: any real phone or tablet. Address and Language are saved only; nothing reads them yet. Fit: What's new card only, CI result in the next entry.

## 19 Dec early: controls match Pebble, one Home card
- Control types now follow Pebble (read from its page): long lists are drop-downs (time zone, language, currency, date format, start page, quiet hours and send times, refresh interval); two to four short choices stay segmented; effects are a Reduce motion switch.
- Birthday sits in the Profile card. Short notes under settings were removed.
- Home on tablet and desktop: one big card with the greeting (or the day name and Back to today when another day is picked), date, the ring and its parts. Picking a day or changing week updates it. Phones keep the header greeting.
- Fit: Reduce motion switch and a Start page drop-down only; it has none of the region settings.
- Checked: desktop in Playwright at 1920 px, HQ CI green. Not checked: any phone or tablet, the drop-down scrolling with 400+ time zones on a real device.

## 19 Dec early: sub pill animation, Home cards like Pebble
- Desktop: the page pill under the tabs was rebuilt on every click, so its highlight never slid. It now keeps its buttons and only moves the highlight (checked in Playwright: the highlight travels over about 400 ms). HQ and Fit: the page pill fades to the new tab's pages, and the capsule slides when a page inside a tab is picked (GlassNav.kt, same change in both). Not checked on a device.
- Home on tablet and desktop: one big card (greeting, ring in the middle, big percentage and parts on the right, 320 dp tall), the week strip with a round arrow each side and tall tiles ("Sat · today"), and one card of four areas with a title, a value, a bar, one line of text and "Open". Phones keep their layout. Fit has no Home, so nothing to change there.
- Checked: desktop in Playwright at 1920 px, HQ CI green. Not checked: layout on a real tablet or phone. The bars for Life, Career and Create stay empty because there is no done count for tasks yet.
- Areas bars: Life, Career and Create fill with the share of open tasks that are not overdue (the app only holds open tasks, so there is no done count). Health fills with done over planned.
