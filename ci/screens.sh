#!/usr/bin/env bash
# Runs inside the emulator job. Never fails the job on one bad screen: every step is best effort and logged.
set -u
mkdir -p out
log() { echo "== $*" | tee -a out/log.txt; }

# Let the emulator settle first. Last run, a "Pixel Launcher isn't responding" dialog sat over every screen,
# so the screen reader dump found nothing to tap. Hide system error dialogs and close any that are open.
adb wait-for-device
until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ]; do sleep 2; done
sleep 25
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure show_first_crash_dialog_dev_option 0
adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
adb shell input keyevent 82; adb shell input keyevent 3; sleep 5
# Links in the demo data would open Chrome's first-run screen and strand the run there.
adb shell pm disable-user --user 0 com.android.chrome >/dev/null 2>&1
adb install -r fit.apk >>out/log.txt 2>&1
adb install -r hq.apk >>out/log.txt 2>&1
adb shell pm grant uk.woozy.hq android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell dumpsys package uk.woozy.hq | grep -i "READ_SUMMARY" >>out/log.txt 2>&1

shot() { sleep 2; adb exec-out screencap -p > "out/$1.png"; log "shot $1"; }

# Taps the first on-screen element whose text (or description) equals $1, ignoring case.
tap() {
  for attempt in 1 2 3; do
    adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
    adb shell rm -f /sdcard/ui.xml
    res=$(adb shell uiautomator dump /sdcard/ui.xml 2>&1 | tr -d '\r')
    case "$res" in *"dumped to"*) ;; *) log "dump failed ($1): $res"; res=$(adb shell uiautomator dump --compressed /sdcard/ui.xml 2>&1 | tr -d '\r'); log "compressed dump: $res";; esac
    adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1 || : > /tmp/ui.xml
    xy=$(python3 - "$1" <<'PY'
import re, sys
want = sys.argv[1].lower()
xml = open('/tmp/ui.xml', encoding='utf-8', errors='ignore').read()
nodes = []
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = (re.search(r' text="([^"]*)"', n) or [None, ''])[1].lower()
    d = (re.search(r' content-desc="([^"]*)"', n) or [None, ''])[1].lower()
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if b: nodes.append((t, d, tuple(map(int, b.groups()))))
# Exact label first, then a label that starts with it (a tab announced as "Health, tab 3 of 5", say).
# Among matches, prefer the navigation: the bottom pill on a phone or the left sidebar on a tablet,
# so a task called "Health" in a list is not tapped instead of the Health tab.
W = max((x[2][2] for x in nodes), default=1); H = max((x[2][3] for x in nodes), default=1)
def in_nav(x):
    x1, y1, x2, y2 = x[2]
    return y1 > H * 0.82 or x2 < W * 0.08   # bottom pill, or the narrow sidebar rail
exact = [x for x in nodes if want in (x[0], x[1])]
loose = [x for x in nodes if x[0].startswith(want) or x[1].startswith(want)]
pool = exact or loose
hit = next((x for x in pool if in_nav(x)), None) or (pool[0] if pool else None)
if hit:
    x1, y1, x2, y2 = hit[2]
    print((x1 + x2) // 2, (y1 + y2) // 2)
PY
)
    if [ -n "$xy" ]; then adb shell input tap $xy; log "tap $1 at $xy"; return 0; fi
    sleep 2
  done
  log "tap $1: not found; on screen: $(grep -o ' text="[^"]\+"' /tmp/ui.xml | head -12 | tr '\n' ' ')"
  cp /tmp/ui.xml "out/ui-miss-$(echo "$1" | tr ' ' '_').xml" 2>/dev/null
  return 1
}

scroll_down() { adb shell input swipe $(($W/2)) $(($H*3/4)) $(($W/2)) $(($H/4)) 300; }

# Back out of any sub-page the app reopened on, until a tab label is on screen (at most three backs).
# Only presses back while the app is in front; if a back leaves the app, it is opened again and left there.
to_root() {
  local pkg=$2
  for i in 1 2 3 4; do
    adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
    grep -qi "text=\"$1\"\|content-desc=\"$1" /tmp/ui.xml && return 0
    if adb shell dumpsys window | grep -q "mCurrentFocus.*$pkg"; then
      [ "$i" -lt 4 ] && { adb shell input keyevent 4; sleep 2; }
    else
      adb shell am start -n "$pkg/.MainActivity" >/dev/null; sleep 8
    fi
  done
  log "to_root: $1 not seen"
}

run_fit() {
  local tag=$1
  adb shell am force-stop uk.woozy.fit
  adb shell am start -n uk.woozy.fit/.MainActivity --ez demo true >/dev/null
  sleep 15
  to_root "Diary" uk.woozy.fit
  shot "fit-$tag-1-today"
  scroll_down; shot "fit-$tag-2-today-lower"
  tap "Diary" && shot "fit-$tag-3-diary"
  scroll_down; shot "fit-$tag-3b-diary-lower"
  tap "Train" && shot "fit-$tag-4-train"
  scroll_down; shot "fit-$tag-4b-train-lower"
  scroll_down; shot "fit-$tag-4c-train-bottom"
  tap "Progress" && shot "fit-$tag-5-progress"
  scroll_down; shot "fit-$tag-5b-progress-lower"
  if tap "Measurements"; then sleep 2; shot "fit-$tag-5m-measurements"; adb shell input keyevent 4; sleep 2; fi
  if tap "Progress photos"; then sleep 2; shot "fit-$tag-5p-photos"; adb shell input keyevent 4; sleep 2; fi
  scroll_down; shot "fit-$tag-5c-progress-bottom"
  tap "Home"
  for i in 1 2 3; do adb shell input swipe $(($W/2)) $(($H/4)) $(($W/2)) $(($H*3/4)) 200; done   # back to the top, where the profile button is
  tap "Settings"
  sleep 2; shot "fit-$tag-6a-settings-top"
  scroll_down; shot "fit-$tag-6b-settings-mid"
  for i in 1 2 3 4; do scroll_down; done; shot "fit-$tag-6-settings-about"
  adb shell input keyevent 4
}

run_hq() {
  local tag=$1
  adb shell am force-stop uk.woozy.hq
  adb shell am start -n uk.woozy.hq/.MainActivity --ez demo true >/dev/null
  sleep 12
  tap "Not now" >/dev/null 2>&1 || true   # the battery prompt on first open
  sleep 2
  shot "hq-$tag-1-home"
  scroll_down; shot "hq-$tag-2-home-lower"
  tap "Health" && sleep 2 && shot "hq-$tag-3-health"
  scroll_down; shot "hq-$tag-4-health-lower"
  scroll_down; shot "hq-$tag-5-health-bottom"
  if [ "$tag" = "tablet" ]; then
    tap "Open menu" && sleep 2 && shot "hq-$tag-5a-menu-open"
    tap "Life" && sleep 2 && shot "hq-$tag-5b-menu-life"
    tap "Close menu" && sleep 2
  fi
  tap "Life" && sleep 2 && shot "hq-$tag-7-life"
  scroll_down; shot "hq-$tag-7b-life-lower"
  tap "Apartment" && sleep 4 && shot "hq-$tag-7c-apartment"
  tap "Career" && sleep 2 && shot "hq-$tag-8-career"
  tap "Create" && sleep 2 && shot "hq-$tag-9-create"
  tap "Home" && sleep 2
  tap "Settings" && sleep 2 && shot "hq-$tag-6a-settings-top"
  tap "Appearance" && sleep 2 && shot "hq-$tag-6b-appearance"
  scroll_down; shot "hq-$tag-6c-appearance-lower"
  adb shell input keyevent 4; sleep 2
  tap "Profile and targets" && sleep 2 && shot "hq-$tag-6d-profile"
  adb shell input keyevent 4; sleep 2
  for i in 1 2 3 4 5 6; do scroll_down; done; shot "hq-$tag-6-settings-about"
  adb shell input keyevent 4
}

# Phone (Pixel 6 size, close to the S25 Ultra's 412 dp width)
adb shell wm size reset; adb shell wm density reset
W=1080; H=2400
run_fit phone
run_hq phone

# Galaxy Tab S9 Ultra, landscape: 2960 x 1848 at 340 dpi (about 1393 x 870 dp)
adb shell wm size 2960x1848; adb shell wm density 340
W=2960; H=1848
sleep 3
run_fit tablet
run_hq tablet

# Tablet in dark mode
adb shell cmd uimode night yes; sleep 2
adb shell am force-stop uk.woozy.fit; adb shell am start -n uk.woozy.fit/.MainActivity >/dev/null; sleep 8; shot "fit-tablet-dark-today"
adb shell am force-stop uk.woozy.hq; adb shell am start -n uk.woozy.hq/.MainActivity >/dev/null; sleep 10; shot "hq-tablet-dark-home"
adb shell cmd uimode night no

# Portrait tablet too
adb shell wm size 1848x2960; sleep 2
adb shell am force-stop uk.woozy.hq; adb shell am start -n uk.woozy.hq/.MainActivity >/dev/null; sleep 10; shot "hq-tablet-portrait-home"
adb shell am force-stop uk.woozy.fit; adb shell am start -n uk.woozy.fit/.MainActivity >/dev/null; sleep 8; shot "fit-tablet-portrait-today"
adb logcat -d -t 4000 | grep -E "AndroidRuntime|FATAL|uk.woozy" | tail -200 > out/logcat.txt
exit 0
