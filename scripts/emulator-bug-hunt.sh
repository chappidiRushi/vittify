#!/usr/bin/env bash
set -euo pipefail

PKG="com.reddy.vittify.debug"
ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

RUN_MONKEY=true
TEST_CLASS=""

for arg in "$@"; do
  case "$arg" in
    --no-monkey)
      RUN_MONKEY=false
      ;;
    --class=*)
      TEST_CLASS="${arg#*=}"
      ;;
    *)
      echo "Unknown argument: $arg"
      echo "Usage: $0 [--no-monkey] [--class=com.reddy.vittify.bughunt.SomeTest]"
      exit 2
      ;;
  esac
done

TIMESTAMP="$(date +%Y%m%d_%H%M%S)"
REPORT_DIR="$ROOT_DIR/build/reports/bug-hunt/$TIMESTAMP"
DIAG_DIR="$REPORT_DIR/diagnostics"
mkdir -p "$DIAG_DIR"

echo "=== Vittify Emulator Bug Hunt ==="
echo "Report directory: $REPORT_DIR"

if ! command -v adb >/dev/null 2>&1; then
  echo "ERROR: adb not found on PATH."
  exit 1
fi

DEVICE_SERIAL="$(adb devices | awk 'NR>1 && $2=="device" {print $1; exit}')"
if [[ -z "$DEVICE_SERIAL" ]]; then
  echo "ERROR: No online Android emulator/device found via 'adb devices'."
  exit 1
fi
echo "Target device: $DEVICE_SERIAL"

# Clear old device-side crash files & bug-hunt artifacts
adb -s "$DEVICE_SERIAL" shell "run-as $PKG rm -f cache/vittify_crash_*.txt" 2>/dev/null || true
adb -s "$DEVICE_SERIAL" shell "rm -rf /sdcard/Android/data/$PKG/files/bug-hunt/* /data/local/tmp/vittify-bug-hunt/*" 2>/dev/null || true

# Start live logcat crash/ANR/StrictMode capture
adb -s "$DEVICE_SERIAL" logcat -c
LOGCAT_FULL="$REPORT_DIR/logcat_full.txt"
adb -s "$DEVICE_SERIAL" logcat -v time > "$LOGCAT_FULL" 2>&1 &
LOGCAT_PID=$!

cleanup() {
  if kill -0 "$LOGCAT_PID" 2>/dev/null; then
    kill "$LOGCAT_PID" 2>/dev/null || true
    wait "$LOGCAT_PID" 2>/dev/null || true
  fi
}
trap cleanup EXIT

run_instrumented_suite() {
  local label="$1"
  local classes="$2"
  local logfile="$3"
  local rc=0
  echo "  -> Running $label..."
  ./gradlew :app:connectedStandardDebugAndroidTest \
    -Pandroid.testInstrumentationRunnerArguments.class="$classes" \
    --console=plain | tee "$logfile" || rc=$?
  return "$rc"
}

echo ""
echo "[1/3] Running instrumented bug-hunting suites on emulator..."
GRADLE_EXIT=0
CRAWLER_EXIT=0

if [[ -n "$TEST_CLASS" ]]; then
  run_instrumented_suite "$TEST_CLASS" "$TEST_CLASS" "$REPORT_DIR/gradle_androidTest.log" || GRADLE_EXIT=$?
else
  DETERMINISTIC_CLASSES="com.reddy.vittify.ExampleInstrumentedTest,com.reddy.vittify.bughunt.DatabaseMigrationAndSqliteBugHuntTest,com.reddy.vittify.bughunt.DeepLinkAndIntentBugHuntTest,com.reddy.vittify.bughunt.RealAppFlowAndEdgeCaseBugHuntTest,com.reddy.vittify.bughunt.BusinessLogicTransactionAuditBugHuntTest"
  run_instrumented_suite "deterministic bug-hunt suites" "$DETERMINISTIC_CLASSES" "$REPORT_DIR/gradle_androidTest.log" || GRADLE_EXIT=$?

  # Isolate exploratory UI crawler so any process-killing crash it triggers cannot abort other suites
  run_instrumented_suite "exploratory UI crawler" "com.reddy.vittify.bughunt.EmulatorUiCrawlerBugHuntTest" "$REPORT_DIR/gradle_crawlerTest.log" || CRAWLER_EXIT=$?
fi

# Pull diagnostics persisted to /data/local/tmp/vittify-bug-hunt/
adb -s "$DEVICE_SERIAL" pull "/data/local/tmp/vittify-bug-hunt/." "$DIAG_DIR/" >/dev/null 2>&1 || true

MONKEY_EXIT=0
if [[ "$RUN_MONKEY" == "true" ]]; then
  echo ""
  echo "[2/3] Installing standardDebug APK & running live-process ADB Monkey fuzz pass..."
  ./gradlew :app:installStandardDebug --console=plain > "$REPORT_DIR/install_debug.log" 2>&1 || true
  adb -s "$DEVICE_SERIAL" shell "pm grant $PKG android.permission.POST_NOTIFICATIONS" 2>/dev/null || true
  adb -s "$DEVICE_SERIAL" shell "am force-stop $PKG" 2>/dev/null || true
  adb -s "$DEVICE_SERIAL" shell "am start -W -n $PKG/com.reddy.vittify.MainActivityOriginal" >/dev/null 2>&1 || true
  sleep 2

  adb -s "$DEVICE_SERIAL" shell monkey -p "$PKG" \
    --throttle 120 \
    --pct-touch 55 \
    --pct-motion 20 \
    --pct-nav 15 \
    --pct-appswitch 5 \
    --pct-syskeys 5 \
    -s 424242 \
    350 > "$REPORT_DIR/monkey.log" 2>&1 || MONKEY_EXIT=$?
fi

echo ""
echo "[3/3] Collecting crashes, ANRs, and diagnostics..."
cleanup

# Pull any Vittify CrashHandler files generated in app cacheDir
CRASH_FILES="$(adb -s "$DEVICE_SERIAL" shell "run-as $PKG ls cache/" 2>/dev/null | tr -d '\r' | grep '^vittify_crash_' || true)"
CRASH_FILE_COUNT=0
if [[ -n "$CRASH_FILES" ]]; then
  while IFS= read -r fname; do
    [[ -z "$fname" ]] && continue
    CRASH_FILE_COUNT=$((CRASH_FILE_COUNT + 1))
    adb -s "$DEVICE_SERIAL" shell "run-as $PKG cat cache/$fname" > "$REPORT_DIR/$fname" 2>/dev/null || true
  done <<< "$CRASH_FILES"
fi

# Extract key bug signals & structured bug-hunt reports from logcat
BUG_SIGNALS="$REPORT_DIR/bug_signals.txt"
grep -nE "VittifyCrash|FATAL EXCEPTION|AndroidRuntime|ANR in|SQLiteException|StrictMode policy violation" "$LOGCAT_FULL" > "$BUG_SIGNALS" || true
SIGNAL_COUNT="$(wc -l < "$BUG_SIGNALS" | tr -d ' ')"

grep -nE "VittifyBugHuntReport|VittifyBugHuntStep" "$LOGCAT_FULL" > "$REPORT_DIR/bug_hunt_trace.txt" || true

# Check if :crash process is currently alive
CRASH_PROC_ACTIVE=0
if adb -s "$DEVICE_SERIAL" shell "ps -A" | grep -q "${PKG}:crash"; then
  CRASH_PROC_ACTIVE=1
  adb -s "$DEVICE_SERIAL" exec-out screencap -p > "$DIAG_DIR/crash_activity_screen.png" 2>/dev/null || true
fi

echo ""
echo "=== Bug-Hunt Summary ==="
echo "Deterministic suite exit    : $GRADLE_EXIT"
echo "Exploratory crawler exit    : $CRAWLER_EXIT"
echo "Monkey fuzz exit code       : $MONKEY_EXIT"
echo "Vittify crash files found   : $CRASH_FILE_COUNT"
echo "Crash process (:crash) live : $CRASH_PROC_ACTIVE"
echo "Logcat bug signal lines     : $SIGNAL_COUNT"
echo "Diagnostics folder          : $DIAG_DIR"
echo "Full report folder          : $REPORT_DIR"

if [[ -f "$DIAG_DIR/a11y_audit_home.txt" ]]; then
  echo ""
  echo "--- Accessibility Audit Preview ---"
  head -n 20 "$DIAG_DIR/a11y_audit_home.txt"
fi

if [[ "$GRADLE_EXIT" -ne 0 || "$CRAWLER_EXIT" -ne 0 || "$MONKEY_EXIT" -ne 0 || "$CRASH_FILE_COUNT" -ne 0 || "$CRASH_PROC_ACTIVE" -ne 0 ]]; then
  echo ""
  echo "BUGS OR FAILURES DETECTED. Inspect $REPORT_DIR for logs, crash dumps, and screenshots."
  exit 1
fi

echo ""
echo "Bug hunt finished cleanly with 0 crashes or test failures."
