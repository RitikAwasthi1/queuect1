# queuectl

A CLI-based background job queue system in Java. It runs jobs as shell
commands through a pool of worker threads, retries failures with exponential
backoff, moves permanently-failing jobs to a Dead Letter Queue (DLQ), and
persists everything to a local SQLite database so state survives restarts.

## Tech Stack

- Java 17+
- [picocli](https://picocli.info/) — CLI argument parsing / subcommands
- [sqlite-jdbc](https://github.com/xerial/sqlite-jdbc) — embedded, file-based persistence
- Maven — build

No other frameworks. JSON parsing for the `enqueue` payload is a small
hand-written parser (see `JsonUtil`), since the payload shape is a flat
object with a handful of known fields — adding a full JSON library for that
wasn't worth the extra dependency.

---

## 1. Setup Instructions

### Prerequisites
- JDK 17 or newer
- Maven 3.6+

### Build

```bash
git clone <this-repo-url>
cd queuectl
mvn clean package
```

This produces a single runnable, dependency-bundled jar:

```
target/queuectl.jar
```

### Run

```bash
java -jar target/queuectl.jar --help
```

(Optional) add an alias so you can just type `queuectl`:

```bash
alias queuectl='java -jar /full/path/to/target/queuectl.jar'
```

All examples below assume that alias, or you can substitute
`java -jar target/queuectl.jar` for `queuectl` everywhere.

---

## 2. Usage Examples

### Enqueue a job

```bash
$ queuectl enqueue '{"id":"job1","command":"echo Hello World"}'
Job enqueued successfully.
ID         : job1
Command    : echo Hello World
Max Retries: 3
```

`id` and `max_retries` are optional — omit `id` and one is generated
(UUID), omit `max_retries` and the configured default (3) is used.

```bash
$ queuectl enqueue '{"command":"sleep 2"}'
Job enqueued successfully.
ID         : 6d1f6d3a-2f3a-4e2b-9b8b-0b8b5a7b2b10
Command    : sleep 2
Max Retries: 3
```

### Start workers

Runs in the **foreground** of the current terminal — this is the worker
process. Open a separate terminal for other commands while it runs.

```bash
$ queuectl worker start --count 3
==================================
Starting Workers...
==================================
Worker started: worker-1
Worker started: worker-2
Worker started: worker-3
Workers running with count = 3.
Press Ctrl+C, or run 'queuectl worker stop' from another terminal, to shut down gracefully.
----------------------------------------
Worker : worker-1
Job    : job1
Command: echo Hello World
Status : COMPLETED
Exit Code : 0
Output:
Hello World
```

### Stop workers gracefully (from another terminal)

```bash
$ queuectl worker stop
Stop signal sent. The running worker process will finish in-flight jobs and shut down.
```

The `worker start` process finishes any job currently executing, then exits
cleanly. Ctrl+C on the `worker start` terminal does the same thing.

### Status

```bash
$ queuectl status
==================================
Queue Status
==================================
PENDING     : 1
PROCESSING  : 0
COMPLETED   : 4
FAILED      : 0
DEAD        : 1
----------------------------------
Total jobs  : 6
Workers     : NOT RUNNING
==================================
```

### List jobs

```bash
$ queuectl list
$ queuectl list --state pending
```

### Dead Letter Queue

```bash
$ queuectl dlq list
$ queuectl dlq retry job1
Job 'job1' has been re-queued (state = PENDING, attempts reset to 0).
```

### Configuration

```bash
$ queuectl config set max-retries 5
$ queuectl config set backoff-base 3
$ queuectl config get max-retries
$ queuectl config list
KEY            VALUE      SOURCE
----------------------------------------
max-retries    5          configured
backoff-base   2          default
```

---

## 3. Architecture Overview

### Job lifecycle

```
PENDING --(worker claims it)--> PROCESSING --success--> COMPLETED
                                     |
                                   failure
                                     |
                     attempts < max_retries?  --yes--> PENDING (with next_run_at delay)
                                     |
                                     no
                                     |
                                    DEAD  (visible via `dlq list`, recoverable via `dlq retry`)
```

Each job row stores: `id, command, state, attempts, maxRetries, createdAt,
updatedAt, next_run_at, claimed_by`.

### Data persistence

A single SQLite file, `queuectl.db`, created in the working directory on
first run (`Database.createTable()`). Two tables: `jobs` and `config`. Using
an embedded SQL database (rather than raw JSON files) means job claiming can
be done as a single atomic SQL statement — see below — instead of hand-rolled
file locking.

### Worker / concurrency model

- `queuectl worker start --count N` spins up N `Worker` instances on a fixed
  thread pool (`WorkerManager` / `ExecutorService`), all inside **one JVM
  process** that runs in the foreground of the terminal it was started from.
- Each `Worker` loops: try to claim a job, run it, record the result, repeat.
  If no job is available it polls every second.
- **No two workers (or two separate worker processes pointed at the same DB
  file) can pick up the same job.** Claiming is done with a single
  `UPDATE ... WHERE id = (SELECT ... LIMIT 1) RETURNING *` statement
  (`JobRepository.claimNextJob`). The row only flips from `PENDING` to
  `PROCESSING` if the subquery still sees it as `PENDING` at the moment the
  update runs, so the claim and the read happen atomically — this is what
  prevents duplicate processing, rather than an in-memory lock (which
  wouldn't help across separate worker processes anyway).
- Commands are executed via `ProcessBuilder` (`sh -c` on Linux/macOS,
  `cmd /c` on Windows), with stdout/stderr merged and captured.

### Retry & backoff

`delay = backoff_base ^ attempts` seconds, computed in `Worker.run()`.
`next_run_at` is stamped on the job so `claimNextJob` skips it until that
time has passed, even though the job is technically back in `PENDING`
in between attempts.

### Graceful start/stop across separate CLI invocations

Since `worker start` and `worker stop` are two separate process invocations
(you run them in two different terminals), a simple file-based handshake is
used:

- `worker.flag` — created when `worker start` begins, removed when it exits.
  Lets `status` and `worker stop` know a worker process is active.
- `worker.stop` — created by `worker stop`; the running `worker start`
  process polls for this file every 500ms and, once seen, stops accepting
  new work, waits (up to 30s) for in-flight jobs to finish, then exits and
  cleans up both files. A JVM shutdown hook does the same cleanup if the
  process receives Ctrl+C instead.

### Configuration

`max-retries` and `backoff-base` are stored in the `config` table
(`ConfigRepository`) and read by `EnqueueCommand` / `WorkerManager` at the
moments they're needed, so changes via `config set` take effect for
subsequently enqueued jobs / subsequently started worker pools.

---

## 4. Assumptions & Trade-offs

- **One worker-start process per queue at a time.** `worker.flag` is a
  simple mutual-exclusion marker to stop you from accidentally starting two
  independent `worker start` processes against the same DB file. If the
  process is killed with `kill -9` (not Ctrl+C) the flag file can be left
  behind; delete `worker.flag` manually in that case. This was chosen over a
  more complex PID-liveness check to keep the mechanism simple and
  transparent (it's just a file you can inspect).
- **JSON parsing is hand-rolled and intentionally minimal** — it supports
  flat objects with string/number values, which is exactly what the job
  spec needs (`id`, `command`, `max_retries`). It does not support nested
  objects or arrays. This avoids pulling in a JSON library for a three-field
  payload.
- **SQLite over raw JSON files** for persistence, specifically so that
  atomic job-claiming could be expressed as a single SQL statement rather
  than hand-rolled file locking — this is what satisfies the "prevent
  duplicate processing" requirement.
- **Retries stay `PENDING` with a future `next_run_at`** rather than
  introducing a separate `SCHEDULED` state, to keep the state machine to
  exactly the five states in the spec.
- **`sqlite-jdbc` is pinned to `3.42.0.0`.** Newer `3.45+` releases added a
  runtime dependency on `slf4j-api` that isn't declared as a transitive Maven
  dependency in the same way, which caused `NoClassDefFoundError` for
  `org.slf4j.LoggerFactory` at runtime; `3.42.0.0` is dependency-free at
  runtime and confirmed working end-to-end.
- **Command execution uses the OS shell (`sh -c` / `cmd /c`)** so pipes,
  `&&`, and env expansion in job commands behave as an operator would expect
  from a shell string, rather than only supporting a single bare executable.

---

## 5. Testing Instructions

An automated end-to-end script is provided at `test/run_tests.sh`. It builds
the project, then runs through every scenario in the assignment brief using
an isolated, temporary database file (so it never touches your real
`queuectl.db`):

```bash
chmod +x test/run_tests.sh
./test/run_tests.sh
```

It checks:
1. A basic job reaches `COMPLETED`.
2. A failing job retries with backoff, then lands in the DLQ.
3. Six jobs across three concurrent workers all complete exactly once (no
   duplicate processing).
4. A nonexistent command fails gracefully (non-zero exit, no crash) and
   still reaches the DLQ after exhausting retries.
5. Job data is visible again from a brand-new process (persistence).

Example output:

```
==================================================
RESULTS: 6 passed, 0 failed
==================================================
```

### Manual verification

You can also drive it by hand in two terminals:

```bash
# Terminal 1
java -jar target/queuectl.jar worker start --count 2

# Terminal 2
java -jar target/queuectl.jar enqueue '{"command":"echo hi"}'
java -jar target/queuectl.jar enqueue '{"command":"exit 1","max_retries":2}'
java -jar target/queuectl.jar status
java -jar target/queuectl.jar dlq list
java -jar target/queuectl.jar worker stop
```

---

## CLI Reference

| Command | Description |
|---|---|
| `queuectl enqueue '<json>'` | Add a new job. `command` required; `id`, `max_retries` optional. |
| `queuectl worker start --count N` | Start N worker threads (foreground). |
| `queuectl worker stop` | Signal a running worker process to shut down gracefully. |
| `queuectl status` | Summary of job states and whether workers are running. |
| `queuectl list [--state STATE]` | List jobs, optionally filtered by state. |
| `queuectl dlq list` | List dead-lettered jobs. |
| `queuectl dlq retry <id>` | Re-queue a dead job (resets attempts to 0). |
| `queuectl config set <key> <value>` | Set `max-retries` or `backoff-base`. |
| `queuectl config get <key>` | Read a single config value. |
| `queuectl config list` | List all known config keys with effective values. |
