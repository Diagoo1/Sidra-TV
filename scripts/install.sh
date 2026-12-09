#!/bin/sh
# Sidra TV: install and set up from macOS, Linux or Termux (Android phone). Needs adb (Termux: pkg install android-tools) and curl.
#   sh scripts/install.sh 192.168.1.50 [path/to/Sidra.apk]
# On the TV first: Settings > About > press Build number 7 times > Developer options > USB debugging (and Network debugging).
set -e
IP="$1"; APK="$2"
[ -n "$IP" ] || { echo "usage: sh install.sh <tv-ip> [apk]"; exit 1; }
PKG=com.sidra.tv
SVC=com.sidra.tv/com.sidra.tv.RemoteAccess
adb connect "$IP:5555"
echo 'If the TV asks "Allow USB debugging?", choose Always allow.'
if [ -z "$APK" ]; then
  APK="${TMPDIR:-/tmp}/Sidra.apk"
  echo "Getting the latest Sidra..."
  curl -L -o "$APK" https://github.com/Diagoo1/Sidra-TV/releases/latest/download/Sidra.apk
fi
A() { adb -s "$IP:5555" "$@"; }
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
A shell monkey -p $PKG -c android.intent.category.LAUNCHER 1 >/dev/null
echo "Done. Turn USB debugging off on the TV when you finish."
