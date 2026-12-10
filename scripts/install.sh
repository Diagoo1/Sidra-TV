#!/bin/sh
# Sidra TV: install and set up from macOS, Linux or Termux (Android phone). Needs adb (Termux: pkg install android-tools) and curl.
#   sh scripts/install.sh 192.168.1.50 [path/to/Sidra.apk]
# After installing it asks about the apps on the TV: keep, turn off, or remove. To turn the disabled ones back on:
#   sh scripts/install.sh 192.168.1.50 --restore
# On the TV first: Settings > About > press Build number 7 times > Developer options > USB debugging (and Network debugging).
set -e
IP="$1"; APK="$2"
[ -n "$IP" ] || { echo "usage: sh install.sh <tv-ip> [apk]"; exit 1; }
PKG=com.sidra.tv
SVC=com.sidra.tv/com.sidra.tv.RemoteAccess
adb connect "$IP:5555"
echo 'If the TV asks "Allow USB debugging?", choose Always allow.'
A() { adb -s "$IP:5555" "$@"; }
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
A shell appops set $PKG SYSTEM_ALERT_WINDOW allow
A shell appops set $PKG REQUEST_INSTALL_PACKAGES allow
A shell appops set $PKG SCHEDULE_EXACT_ALARM allow
A shell pm grant $PKG android.permission.POST_NOTIFICATIONS || true
A shell dumpsys deviceidle whitelist +$PKG >/dev/null
CUR=$(A shell settings get secure enabled_accessibility_services | tr -d '\r')
case "$CUR" in
  *$SVC*) ;;
  ""|null) A shell "settings put secure enabled_accessibility_services '$SVC'"; A shell settings put secure accessibility_enabled 1 ;;
  *) A shell "settings put secure enabled_accessibility_services '$CUR:$SVC'"; A shell settings put secure accessibility_enabled 1 ;;
esac
A shell cmd role add-role-holder --user 0 android.app.role.HOME $PKG || true
A shell cmd package set-home-activity $PKG/.MainActivity >/dev/null || true

# ---- turn the old home screen off, only once Home really opens Sidra ----
HOME_QUERY="-a android.intent.action.MAIN -c android.intent.category.HOME"
home_is_sidra() { A shell "cmd package resolve-activity --brief $HOME_QUERY" </dev/null | grep -q "$PKG/"; }
if home_is_sidra; then
  OTHERS=$(A shell "cmd package query-activities --brief $HOME_QUERY" </dev/null | tr -d '\r' | sed -n 's/^ *\([A-Za-z0-9_.]*\)\/[^ ]*$/\1/p' |
    grep -vE '^(android|com\.sidra\..*|com\.cvte\..*|.*(settings|setup|wraith|provision).*)$' | sort -u || true)
  if A shell pm path com.smartdevice.global.service </dev/null | grep -q package:; then OTHERS=$(echo "$OTHERS" | grep -vx com.google.android.apps.tv.launcherx || true); fi
  OFF=""
  for p in $OTHERS; do if A shell pm disable-user --user 0 "$p" </dev/null | grep -q disabled; then OFF="$OFF $p"; fi; done
  if home_is_sidra; then
    for p in $OFF; do echo "$p" >>"$HOME/.sidra-disabled-$IP.txt"; echo "Old home screen turned off: $p"; done
    echo "The Home button now opens Sidra."
  else
    for p in $OFF; do A shell pm enable --user 0 "$p" </dev/null >/dev/null; done
    echo "The old home screen was switched back on, to be safe."
  fi
else
  echo "The TV did not make Sidra the home screen: press Home on the remote and choose Sidra. The old one was left as it is."
fi
A shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null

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
  read -r a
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
  read -r off
  printf 'Numbers to REMOVE for good, with their data (Enter = none): '
  read -r gone
  n=0; REMOVE=""
  for p in $MINE; do
    n=$((n + 1))
    if has "$gone" $n; then REMOVE="$REMOVE $p"; elif has "$off" $n; then turn_off "$p"; fi
  done
  if [ -n "$REMOVE" ]; then
    for p in $REMOVE; do echo "  will be removed: $p"; done
    printf 'Type yes to remove them: '
    read -r ok
    if [ "$ok" = "yes" ]; then for p in $REMOVE; do A shell pm uninstall --user 0 "$p" </dev/null; done; fi
  fi
fi
echo "Done. Turn USB debugging off on the TV when you finish."
