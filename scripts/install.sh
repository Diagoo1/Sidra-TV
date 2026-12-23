#!/bin/sh
# Sidra TV: install and set up from macOS, Linux or Termux (Android phone). Needs adb (Termux: pkg install android-tools) and curl.
#   sh scripts/install.sh 192.168.1.50 [path/to/Sidra.apk]
# After installing it asks about the apps on the TV: keep, turn off, or remove. To turn the disabled ones back on:
#   sh scripts/install.sh 192.168.1.50 --restore
# On the TV first: Settings > About > press Build number 7 times > Developer options > USB debugging (and Network debugging).
set -e
IP="$1"; APK="$2"
[ -n "$IP" ] || { echo "usage: sh install.sh <tv-ip> [apk]"; exit 1; }
PKG=com.sidra.tv.app
SVC=com.sidra.tv.app/com.sidra.tv.RemoteAccess
adb connect "$IP:5555" </dev/null
echo 'If the TV asks "Allow USB debugging?", choose Always allow.'
A() { adb -s "$IP:5555" "$@" </dev/null; }   # adb must not eat what the person types at the questions
LEDGER="$HOME/.sidra-disabled-$IP.txt"
if [ "$APK" = "--restore" ]; then
  [ -f "$LEDGER" ] || { echo "Nothing was turned off from this computer."; exit 0; }
  for p in $(cat "$LEDGER"); do A shell pm enable --user 0 "$p" </dev/null; done
  rm "$LEDGER"
  exit 0
fi
if [ -z "$APK" ]; then
  APK="${TMPDIR:-/tmp}/Sidra.apk"
  echo "Getting the latest Sidra..."
  curl -L -o "$APK" https://github.com/Diagoo1/Sidra-TV/releases/latest/download/Sidra.apk
fi
A install -r "$APK"
A shell appops set $PKG SYSTEM_ALERT_WINDOW allow || true
A shell appops set $PKG REQUEST_INSTALL_PACKAGES allow || true
A shell appops set $PKG SCHEDULE_EXACT_ALARM allow >/dev/null 2>&1 || true   # Android 12 and newer only
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS >/dev/null 2>&1 || true   # Android 13 and newer only
A shell dumpsys deviceidle whitelist +$PKG >/dev/null || true
CUR=$(A shell settings get secure enabled_accessibility_services | tr -d '\r')
case "$CUR" in
  *$SVC*) ;;
  ""|null) A shell "settings put secure enabled_accessibility_services '$SVC'"; A shell settings put secure accessibility_enabled 1 ;;
  *) A shell "settings put secure enabled_accessibility_services '$CUR:$SVC'"; A shell settings put secure accessibility_enabled 1 ;;
esac

# ---- make the Home button open Sidra (unified detect, claim, disable, KEYCODE_HOME verify, auto-rollback) ----
HOME_QUERY="-a android.intent.action.MAIN -c android.intent.category.HOME"
resolve_home() { A shell "cmd package resolve-activity --brief $HOME_QUERY" </dev/null | tr -d '\r' | grep -oE '[A-Za-z0-9_.-]+/[A-Za-z0-9_.$]+' | tail -n 1 || true; }
home_is_sidra() { resolve_home | grep -q "^$PKG/"; }
top_activity() {
  A shell "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity|ResumedActivity|mFocusedActivity'" </dev/null | tr -d '\r' | grep -oE '[A-Za-z0-9_.-]+/[A-Za-z0-9_.$]+' | head -n 1 ||
  A shell "dumpsys window windows | grep -E 'mCurrentFocus|mFocusedApp'" </dev/null | tr -d '\r' | grep -oE '[A-Za-z0-9_.-]+/[A-Za-z0-9_.$]+' | head -n 1 || true
}
test_home_key() {
  cur_top=$(top_activity)
  case "$cur_top" in
    $PKG/com.sidra.tv.MainActivity*|$PKG/com.sidra.tv.MainActivity*)
      A shell am start -a android.settings.SETTINGS </dev/null >/dev/null 2>&1 || true
      sleep 0.6 ;;
  esac
  A shell input keyevent KEYCODE_HOME </dev/null >/dev/null 2>&1 || true
  LAST_OPENED=""
  for _ in 1 2 3 4 5 6; do
    sleep 0.45
    LAST_OPENED=$(top_activity)
    case "$LAST_OPENED" in
      $PKG/com.sidra.tv.MainActivity*|$PKG/com.sidra.tv.MainActivity*) return 0 ;;
    esac
  done
  return 1
}
claim_home() {
  A shell cmd role add-role-holder --user 0 android.app.role.HOME $PKG </dev/null >/dev/null 2>&1 || true
  A shell cmd package set-home-activity $PKG/com.sidra.tv.MainActivity </dev/null >/dev/null 2>&1 || true
}
safe_for_wifi() {   # Android forgets a Wi-Fi network when the app that saved it is turned off
  d=$(A shell "dumpsys wifi | grep -E 'mWifiInfo|ID: [0-9]+ SSID|cname='" </dev/null | tr -d '\r')
  echo "$d" | grep -q "cname=$1" || return 0
  id=$(echo "$d" | sed -n 's/.*mWifiInfo.*Net ID: \(-\{0,1\}[0-9][0-9]*\).*/\1/p' | head -n 1)
  if [ -z "$id" ] || [ "$id" = "-1" ]; then A shell ip route </dev/null | grep -q 'dev eth'; return; fi
  owner=$(echo "$d" | awk -v id="$id" 'match($0, /(^|[^A-Za-z])ID: [0-9]+ SSID/) && $0 !~ /mWifiInfo/ { s = substr($0, RSTART, RLENGTH); gsub(/[^0-9]/, "", s); cur = (s == id); next }
    cur && match($0, /cname=[^ ]+/) { print substr($0, RSTART + 6, RLENGTH - 6); exit }')
  [ -n "$owner" ] && [ "$owner" != "$1" ]
}
OFF=""
REFUSED=""
turn_off_home() {
  out=$(A shell pm disable-user --user 0 "$1" </dev/null 2>&1 | tr -d '\r\n' || true)
  case "$out" in
    *disabled*) OFF="$OFF $1" ;;
    *) REFUSED="$REFUSED $1($out)" ;;
  esac
}

PREV_HOME=$(resolve_home)
HOMES_RAW=$(A shell "cmd package query-activities --brief $HOME_QUERY" </dev/null | tr -d '\r')
if ! echo "$HOMES_RAW" | grep -q "$PKG/"; then
  echo "Aborted: Sidra is not registered as a HOME activity on this TV."
else
  HOMES=$(echo "$HOMES_RAW" | sed -n 's/^ *\([A-Za-z0-9_.-]*\)\/[^ ]*$/\1/p' |
    grep -viE '^(android|com\.sidra\..*|com\.cvte\..*|.*settings.*|.*fallback.*|com\.android\.systemui|.*packageinstaller.*|.*permissioncontroller.*)$' | sort -u || true)
  if A shell pm path com.smartdevice.global.service </dev/null | grep -q package:; then HOMES=$(echo "$HOMES" | grep -vx com.google.android.apps.tv.launcherx || true); fi
  WIFI_AT_RISK=""
  HOME_OK=""
  claim_home
  if home_is_sidra && test_home_key; then
    HOME_OK=1
  else
    for p in $(echo "$HOMES" | grep -viE 'setup|wraith|provision' || true); do turn_off_home "$p"; done
    claim_home
    if ! home_is_sidra; then
      for p in $(echo "$HOMES" | grep -iE 'setup|wraith|provision' || true); do
        if safe_for_wifi "$p"; then turn_off_home "$p"; else WIFI_AT_RISK="$p"; fi
      done
      claim_home
    fi
    if home_is_sidra && test_home_key; then HOME_OK=1; fi
  fi

  if [ -n "$HOME_OK" ]; then
    for p in $OFF; do echo "$p" >>"$LEDGER"; echo "Old home screen turned off: $p"; done
    echo "Verified: the Home button now opens Sidra."
  else
    for p in $OFF; do A shell pm enable --user 0 "$p" </dev/null >/dev/null || true; done
    PREV_PKG=$(echo "$PREV_HOME" | cut -d/ -f1)
    if [ -n "$PREV_PKG" ] && [ "$PREV_PKG" != "$PKG" ] && [ "$PREV_PKG" != "android" ]; then
      A shell cmd role add-role-holder --user 0 android.app.role.HOME "$PREV_PKG" </dev/null >/dev/null 2>&1 || true
      A shell cmd package set-home-activity "$PREV_HOME" </dev/null >/dev/null 2>&1 || true
    fi
    if [ -n "$WIFI_AT_RISK" ]; then
      echo "Rolled back to protect Wi-Fi: $WIFI_AT_RISK owns the saved network. Forget and reconnect Wi-Fi on the TV, then retry."
    elif [ -n "$LAST_OPENED" ]; then
      echo "Rolled back: pressing Home still opened $LAST_OPENED instead of Sidra. Refused:$REFUSED"
    else
      echo "Rolled back: the TV did not accept Sidra as Home. Refused:$REFUSED"
    fi
  fi
fi
A shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 || true

# ---- the apps on the TV: keep, turn off or remove ----
turn_off() {
  if A shell pm disable-user --user 0 "$1" </dev/null | grep -q disabled; then echo "$1" >>"$LEDGER"; echo "  off: $1"; else echo "  the TV refused: $1"; fi
}
has() { case " $1 " in *" $2 "*) return 0 ;; *) return 1 ;; esac; }
LIST="$(dirname "$0")/../app/src/main/assets/debloat.txt"
if [ ! -f "$LIST" ]; then
  LIST="${TMPDIR:-/tmp}/sidra-debloat.txt"
  curl -L -o "$LIST" https://raw.githubusercontent.com/Diagoo1/Sidra-TV/main/app/src/main/assets/debloat.txt
fi
ON=$(A shell pm list packages -e </dev/null | tr -d '\r' | sed 's/^package://')
KNOWN=$(grep -v '^#' "$LIST" | tr -d '\r' | awk -F'|' 'NF==3 { gsub(/ /, "", $1); print $1 }')
REC=""
for p in $KNOWN; do if echo "$ON" | grep -qx "$p"; then REC="$REC $p"; fi; done

if [ -n "$REC" ]; then
  printf '\nSafe to turn off (can be undone):\n'
  n=0
  for p in $REC; do n=$((n + 1)); printf '%3d. %s  (%s)\n' $n "$(tr -d '\r' <"$LIST" | awk -F'|' -v p="$p" '{ k = $1; gsub(/ /, "", k) } k == p { sub(/^ /, "", $3); print $3 }')" "$p"; done
  printf 'Enter = turn them all off | numbers = the ones to KEEP (e.g. 2 5) | n = keep all: '
  read -r a || a=n
  if [ "$a" != "n" ]; then
    n=0
    for p in $REC; do n=$((n + 1)); has "$a" $n || turn_off "$p"; done
  fi
fi

MINE=""
for p in $(A shell pm list packages -3 -e </dev/null | tr -d '\r' | sed 's/^package://' | sort); do
  if [ "$p" != "$PKG" ] && ! echo "$KNOWN" | grep -qx "$p"; then MINE="$MINE $p"; fi
done
if [ -n "$MINE" ]; then
  printf '\nApps installed on this TV:\n'
  n=0
  for p in $MINE; do n=$((n + 1)); printf '%3d. %s\n' $n "$p"; done
  printf 'Numbers to TURN OFF (Enter = none): '
  read -r off || off=""
  printf 'Numbers to REMOVE for good, with their data (Enter = none): '
  read -r gone || gone=""
  n=0; REMOVE=""
  for p in $MINE; do
    n=$((n + 1))
    if has "$gone" $n; then REMOVE="$REMOVE $p"; elif has "$off" $n; then turn_off "$p"; fi
  done
  if [ -n "$REMOVE" ]; then
    for p in $REMOVE; do echo "  will be removed: $p"; done
    printf 'Type yes to remove them: '
    read -r ok || ok=""
    if [ "$ok" = "yes" ]; then for p in $REMOVE; do A shell pm uninstall --user 0 "$p" </dev/null; done; fi
  fi
fi
echo "Done. Turn USB debugging off on the TV when you finish."
