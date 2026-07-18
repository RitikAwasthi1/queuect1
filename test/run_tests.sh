#!/usr/bin/env bash
#
# Minimal end-to-end test script for queuectl.
# Builds the project, then exercises every scenario from the assignment:
#   1. Basic job completes successfully.
#   2. Failed job retries with backoff and moves to DLQ.
#   3. Multiple workers process jobs without overlap.
#   4. Invalid commands fail gracefully.
#   5. Job data survives restart.
#
# Run from the project root: ./test/run_tests.sh

set -uo pipefail

PASS=0
FAIL=0

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
WORK_DIR="$(mktemp -d)"
JAR="$ROOT_DIR/target/queuectl.jar"

DB="$WORK_DIR/test.db"
FLAG="$WORK_DIR/worker.flag"
STOP="$WORK_DIR/worker.stop"

run() {
  java -Dqueuectl.db="$DB" \
       -Dqueuectl.workerFlag="$FLAG" \
       -Dqueuectl.stopFlag="$STOP" \
       -jar "$JAR" "$@"
}

pass() { echo "  PASS: $1"; PASS=$((PASS+1)); }
fail() { echo "  FAIL: $1"; FAIL=$((FAIL+1)); }

echo "=================================================="
echo "Building project (mvn clean package)..."
echo "=================================================="
( cd "$ROOT_DIR" && mvn -q clean package )
if [[ ! -f "$JAR" ]]; then
  echo "Build failed: $JAR not found."
  exit 1
fi

echo
echo "=================================================="
echo "1. Basic job completes successfully"
echo "=================================================="
run enqueue '{"id":"t-success","command":"echo hello-from-test"}' > /dev/null
run worker start --count 1 > "$WORK_DIR/w1.log" 2>&1 &
WPID=$!
sleep 2
run worker stop > /dev/null
wait $WPID 2>/dev/null

if run list --state completed | grep -q "t-success"; then
  pass "basic job reached COMPLETED"
else
  fail "basic job did not complete"
fi

echo
echo "=================================================="
echo "2. Failed job retries with backoff and moves to DLQ"
echo "=================================================="
run config set backoff-base 1 > /dev/null
run enqueue '{"id":"t-fail","command":"exit 1","max_retries":2}' > /dev/null
run worker start --count 1 > "$WORK_DIR/w2.log" 2>&1 &
WPID=$!
sleep 4
run worker stop > /dev/null
wait $WPID 2>/dev/null

if run dlq list | grep -q "t-fail"; then
  pass "failing job retried then moved to DLQ"
else
  fail "failing job never reached DLQ"
fi

if grep -q "RETRY" "$WORK_DIR/w2.log"; then
  pass "retry with backoff was logged"
else
  fail "no retry observed in worker log"
fi

echo
echo "=================================================="
echo "3. Multiple workers process jobs without overlap"
echo "=================================================="
for i in 1 2 3 4 5 6; do
  run enqueue "{\"id\":\"t-multi-$i\",\"command\":\"echo job-$i\"}" > /dev/null
done
run worker start --count 3 > "$WORK_DIR/w3.log" 2>&1 &
WPID=$!
sleep 3
run worker stop > /dev/null
wait $WPID 2>/dev/null

COMPLETED_COUNT=$(run list --state completed | grep -c "t-multi-")
if [[ "$COMPLETED_COUNT" -eq 6 ]]; then
  pass "all 6 jobs completed exactly once across 3 workers"
else
  fail "expected 6 completed t-multi jobs, found $COMPLETED_COUNT"
fi

echo
echo "=================================================="
echo "4. Invalid commands fail gracefully"
echo "=================================================="
run enqueue '{"id":"t-invalid","command":"this_binary_does_not_exist_xyz","max_retries":1}' > /dev/null
run worker start --count 1 > "$WORK_DIR/w4.log" 2>&1 &
WPID=$!
sleep 2
run worker stop > /dev/null
wait $WPID 2>/dev/null

if run dlq list | grep -q "t-invalid"; then
  pass "invalid command failed gracefully and reached DLQ (no crash)"
else
  fail "invalid command handling did not behave as expected"
fi

echo
echo "=================================================="
echo "5. Job data survives restart"
echo "=================================================="
# Every CLI invocation above was already a brand new JVM process reading
# from the same SQLite file, which is itself proof of persistence. This
# section just makes that explicit with a fresh process after a pause.
sleep 1
if run list | grep -q "t-success" && run list | grep -q "t-multi-1"; then
  pass "job data is still present in a brand-new process (persistence OK)"
else
  fail "job data missing after restart"
fi

echo
echo "=================================================="
echo "RESULTS: $PASS passed, $FAIL failed"
echo "=================================================="
echo "(temp test files were written to $WORK_DIR)"

if [[ "$FAIL" -ne 0 ]]; then
  exit 1
fi
