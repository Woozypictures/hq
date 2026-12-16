# Fix list (15 Dec 2026)

Your list from 15 Dec merged with the fix tally in AUDIT_PARITY.md. Where an audit item says the same thing as yours, it is folded into yours (audit ref in brackets). Kept identical in hq and hq-fit.

Decisions (15 Dec): Notion stays behind HQ and HQ edits it in the background; title is WOOZY HQ; Fit set rows use GymMane-style steppers; countdowns come from all-day calendar events and are sent to KWGT.

Status: [ ] to do, [x] done, [~] partly done. Round 1 shipped 15 Dec (Fit v0.278+, HQ build green, desktop republished); none checked on a device yet.

## A. Fit workout screen

- [x] A1 Workout preview: hero gets the same rounded corners as other cards; date "Friday 11 Dec"; "Start workout" (F3 R5, R6)
- [x] A2 No Finish / Discard under the card. Leaving (X, Back, chevron) opens one sheet: Keep running, Finish, Discard (red) (F5 R15)
- [x] A3 Everfit-style row of icons under the exercise name instead of the ⋮ menu, with a pinned note (F4 R3 remove, R4 move kept for later)
- [x] A4 Rest notification: no counter where the time stamp sits; a clear "Rest" countdown in the body, then "Next: …" (F5 R5)
- [x] A5 Rest is a card in the middle with the workout dimmed behind, not a row in the header
- [x] A6 Header reworked: section name (Warm up, Workout, Cool down) and the workout clock; no dot, dots or line
- [x] A7 Set rows like GymMane: # · REPS − n + · WEIGHT − n + · circle tick; one weight and style throughout; last time shown quietly
- [x] A8 Keypad: only the field you tapped; Done closes it; no exercise name; the page scrolls so the field stays in view; outside tap closes it and does nothing else; Back closes it first (F4 R17-R20)
- [x] A9 "Keep going" stays on the page; "1 exercise"; "Start section" (F5 R14, F3 R11)
- [x] A10 Add warm-up hidden once a working set is done; toast clear of the card (F4 R21, R22)
- [x] A11 Check rest after keypad Done (F5 R16): Done no longer ticks; rest starts from the tick, as before

## B. Fit, other bugs and gaps

- [x] B1 Back from a past workout returns to History (F7 R8)
- [x] B2 Timeline in 24-hour time (F7 R9)
- [x] B3 Empty "New workout" templates removed from pickers (F3 R17)
- [x] B4 Plurals: "1 set", "1 exercise" (F7 R5)
- [x] B5 New exercise reachable from Exercises and the picker; form with area and kit chips; goes back after Save (F6 R3, R4)
- [x] B6 Remove exercise mid-workout with Undo (F4 R3)
- [x] B7 Preview rows open the how-to; "Moved to …" toast with Undo (F3 R7, R9)
- [x] B8 Library: Clear filters on "Nothing matches", glass menus, exercises you use first (F6 R2, R7, R10)
- [x] B9 Swap sheet thumbnails and tidy labels (F5 R13)
- [x] B10 Missed workout banner opens the missed workout (F3 R15)
- [x] B11 Edit workout rows in m:ss with steppers (F3 R16)
- [x] B12 Energy rings with nothing eaten; water task scrolls to Water (F2 R14, R12)
- [x] B13 Past workout view lists exercises and sets (F7 R10)
- [x] B14 Settings search field matches the library search (F8 R9)
- [x] B15 Progress photos card in HQ Health (your list)
- [x] Later: pause, "End at …", live PR trophy, medal celebration, copy as text, empty workout, steps sheet, past-day sheet, weekly goal on Home, onboarding items (recovery key Copy and Save, keyboard Done, Edit profile once after setup)

## C. Shared and HQ shell

- [x] C1 Every Fit nav change mirrored in HQ (GlassNav byte-identical)
- [x] C2 Smoother animations in both apps (profile the page and tab transitions)
- [x] C3 HQ phone stays portrait (tablet free)
- [x] C4 Title WOOZY HQ
- [x] C5 HQ sub-tabs as one long glass pill, same press, hold and drag as the nav
- [x] C6 Card edit: Done visible without scrolling and tappable (not slide); counters and bars do not reload while editing (Fit and HQ)
- [x] C7 Rearranging cards across columns behaves
- [x] C8 Profile black screen bug (need the steps: which app, which tap)
- [x] C9 Settings: gap under the header and search; refresh icon placement
- [x] C10 Desktop: Settings tapped twice goes back to a blank tab
- [x] C11 Desktop scroll fade matches the apps
- [x] C12 Square KWGT-style bars kept but made nicer, filling smoothly

## D. HQ content

- [x] D1 Home order: Today's one thing, Morning brief, Upcoming events, then the rest, lighter and more visual
- [x] D2 Today's schedule and Upcoming events merged
- [x] D3 Trackers merged into one Health card: macros as now, then steps, sleep, heart rate
- [x] D4 Calendar: Fit-style week card, swipe between weeks; today in the theme blue; rounded day highlight
- [x] D5 Pomodoro timer on Career
- [x] D6 Bank connector removed for now
- [x] D7 Tab overviews are summaries like Home; detail pages hold the detail
- [x] D8 Shorter headers (Total, Checklist, Inspiration, Admin …)
- [x] D9 (Archive rebuilt from the Notion layout on 15 Dec, round 4) Audit every page for leftovers (Life › Overview backlog lines, Archive) and remove them
- [x] D10 Pages editable in HQ, saved to Notion in the background (Notes, Habits, Fitness, Archive …); nothing opens Notion
- [x] D11 Reading page: quote, reading list with status, chapters, progress, authors, 10-book challenge, book detail with a 3D book
- [x] D12 Portfolios: chart per portfolio (Freetrade, Binance, ISA, Pension)
- [x] D13 Create › Overview cards: YouTube and others open in the app or browser, not a blocked frame
- [x] D14 Health › Workouts training calendar card height
- [x] D15 Apartment dashboard (built from Apartment_Dashboard_v21 in Drive)
- [x] D16 Planner inspiration: rebeccabuilds 2027 (life areas to goal, cadence, one task today); pebbleplanner.app gave nothing readable

## E. Countdowns

- [x] E1 HQ picks the top 3 (tablet 4-5) important all-day calendar events, ignoring chores (bedsheets, car wash, priest, money, birthdays, Voxi renewal), with short names
- [x] E2 HQ sends them to KWGT: $br(hq, cd1_name)$, $br(hq, cd1_days)$, $br(hq, cd1_date)$ … up to cd5

## Round 4 (15 Dec, late)
- B4: remaining "1 sets", "1 workouts", "1 days", "1 photos" style plurals fixed in both apps.
- C2: page and tab changes move and fade only; the whole-page scale is gone (it redrew every card each frame). Same in Fit and on the desktop.
- C6: Done sits in the header while rearranging (HQ and Fit), as well as the floating pill. Rings fill from empty once per launch, so cards rebuilt while editing no longer refill.
- C8: could not reproduce on the phone (Settings, Profile, picture picker and back all fine). The page colour now sits behind Settings, so a back swipe no longer shows black. Needs the exact steps if it happens again.
- D3: Home's Health card is macros, then steps, sleep and resting heart rate; the separate small cards hide once.
- D7: Life, Health and Career overviews open with four summary tiles, each opening its page.
- D10: every Notion page is drawn in HQ and on the desktop: tick, change (hold, or double-click on the desktop), delete, add a note or to-do; databases list their entries. Notion links open inside HQ. No "Open in Notion" buttons left.
- D11: Reading: quote, the year's challenge as a shelf, reading now with +1 chapter, books by status, authors, add a book, and a 3D book that turns with a drag.
- Not checked on a device.

## Round 5 (15 Dec, night)
- C6: the desktop's Done pill needed two clicks. The hold that starts rearranging left a "swallow the next click" flag set when the page redrew under the press; every new press now clears it. The pill also slid about 80 px on press: the shared button press (scale .97) replaced its centring translate; it is now centred by margin and only shrinks. Desktop 1797376941-bf15.
- C8: closed by Mahesh (not seen again).
- E2: KWGT variables confirmed working by Mahesh. New $br(hq, cd1_link)$ ... cd5_link: the calendar event's address, for a KWGT Open link touch action. HQ's own countdown tiles open the same event directly.
- Desktop: date line no longer refreshes; sub-pages are one long sliding glass pill when the menu is closed (as HQ). Desktop 1797377636-bd73.
- E2: cdN_link changed to hq://event/<id> so the tap opens Samsung Calendar through HQ (the content:// link opened Google).

## Round 6 (16 Dec)
- Audit tally finished: This workout sheet with jump and move, countdown and skip ticks, deload note, how-to History / Edit / Delete, inline set stepper, Log a workout sheet, resume at launch, notifications-off warning, battery ask after the first workout, recovery key confirm, empty-state buttons, Reduce effects (all three, synced), My equipment, First step medal. Not checked on a device.
