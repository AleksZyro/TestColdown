#!/usr/bin/env bash
set -euo pipefail

package_dir="$(cd -- "${1:?Pass the Android debug artifact directory}" && pwd)"
(
  cd "$package_dir"
  sha256sum --check SHA256SUMS.txt
)
export PATH="${ANDROID_HOME:?Android SDK required}/emulator:${ANDROID_HOME}/platform-tools:$PATH"
logs="$(mktemp -d)"
emulator -avd testcoldown-ci -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect > "$logs/emulator.txt" 2>&1 &
emulator_pid=$!
cleanup() {
  result=$?
  if (( result != 0 )); then
    tail -60 "$logs/emulator.txt" || true
  fi
  timeout 10 adb emu kill >/dev/null 2>&1 || true
  kill "$emulator_pid" 2>/dev/null || true
  return "$result"
}
trap cleanup EXIT

deadline=$((SECONDS + 280))
while :; do
  if ! kill -0 "$emulator_pid" 2>/dev/null; then
    echo "The emulator stopped before boot completed." >&2
    exit 1
  fi
  if [[ "$(timeout 6 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)" == 1 ]]; then
    break
  fi
  if (( SECONDS >= deadline )); then
    echo "Timed out before Android completed boot." >&2
    exit 1
  fi
  sleep 2
done
echo "Android boot completed."
api="$(adb shell getprop ro.build.version.sdk | tr -d '\r')"
test "$api" = 34
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell cmd connectivity airplane-mode enable
adb shell svc wifi disable
adb install "$package_dir/app-debug.apk"
app_id=com.andrin.examcountdown
adb shell pm grant "$app_id" android.permission.POST_NOTIFICATIONS

launch="$(timeout 45 adb shell am start -W -n "$app_id/.MainActivity" | tr -d '\r')"
printf '%s\n' "$launch"
grep -Fx 'Status: ok' <<< "$launch"
pid="$(adb shell pidof "$app_id" | tr -d '\r')"
test -n "$pid"
sleep 3
test "$(adb shell pidof "$app_id" | tr -d '\r')" = "$pid"
top="$(adb shell dumpsys activity activities | tr -d '\r')"
grep -E '(topResumedActivity|mResumedActivity).*com\.andrin\.examcountdown/\.MainActivity' <<< "$top"
echo "The exact debug artifact installed and stayed in the foreground on Android API $api."

python3 scripts/verify-offline-exam.py "${ANDROID_SMOKE_OUTPUT:-android-smoke-evidence}"
