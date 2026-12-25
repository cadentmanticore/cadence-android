#!/usr/bin/env bash
# Scoped ADB helper for your own test devices (computer or Termux). Only these operations exist.
# Enable Developer options and USB or Wireless debugging on the device and accept its authorization prompt.
set -euo pipefail
PKG=com.cadentelite.cadence
LOG="${CADENCE_ADB_LOG:-$HOME/.cadence-adb-audit.log}"
usage() { echo "usage: $0 devices | pair HOST:PORT | connect HOST:PORT | [-s SERIAL] info|install APK|logs|crash|screenshot|tiles|uninstall|revoke"; exit 1; }
target=()
if [ "${1:-}" = "-s" ]; then target=(-s "$2"); shift 2; fi
cmd="${1:-}"; [ -n "$cmd" ] || usage
a() { adb "${target[@]}" "$@"; }
confirm() { read -r -p "$1 Type yes to continue: " r; [ "$r" = yes ]; }
echo "$(date -Is) ${target[*]:-default} $*" >> "$LOG"
case "$cmd" in
  devices) adb devices -l ;;
  pair) adb pair "$2" ;;
  connect) adb connect "$2" ;;
  info) for p in ro.product.model ro.build.version.release ro.build.version.sdk; do a shell getprop "$p"; done
        a shell dumpsys package "$PKG" | grep -m2 -E 'versionName|versionCode' || echo "Cadence is not installed" ;;
  install) confirm "Install $2?" && a install -r "$2" ;;
  logs) pid=$(a shell pidof "$PKG" || true); [ -n "$pid" ] && a logcat -d --pid="$pid" | tail -500 || echo "Cadence is not running" ;;
  crash) a logcat -d -b crash | grep -A30 "$PKG" | tail -200 ;;
  screenshot) a exec-out screencap -p > "cadence-$(date +%s).png" ;;
  tiles) a shell dumpsys activity services "$PKG" | grep -i tile || echo "No tile service is currently bound" ;;
  uninstall) confirm "Uninstall Cadence and erase its data?" && a uninstall "$PKG" ;;
  revoke) echo "On the device: Developer options > Revoke USB debugging authorizations."; adb disconnect ;;
  *) usage ;;
esac
