# Cell import API

Vietnamese walkthrough: [Luồng loading khi import Cell](cell-import-loading-flow.md).

## Upload and workers

`POST /api/cell_info_imports` accepts multipart parameters `sessionId`, `files`,
`insertOption` and `numOfThread`. The controller reads all uploaded bytes, divides
files round-robin into `min(numOfThread, fileCount)` groups, initializes progress
once, then dispatches one async call per group. It returns HTTP 204 without
waiting for file processing. Invalid thread counts and empty file arrays return
HTTP 400. The principal comes from Spring Security; the domain uses the existing
mock compatibility utility.

Each async worker processes its files sequentially. It calls the transactional
loader for each file and increments progress in `finally`, after the call has
returned or thrown. Exceptions escaping the loader are logged and the worker
continues with the next file. Early returns and failed files also count as
finished processing attempts.

## Progress based only on finished files

Progress uses the existing `sessionMap<String, ProgressInfo>`:

- `executedRecords`: number of finished files.
- `totalRecords`: total uploaded files.
- `processType`: `LOAD`.

There is no additional map or progress subtype. There are no per-stage increments,
per-file counter resets or `updateCountPercentage` method. The loader does not
initialize or increment progress. Calling it directly requires the caller to
initialize the total and count completion, as the controller and async worker do.

`GET /api/progress?sessionId=...` returns:

```json
{ "aliveStatus": true, "percent": 66, "message": null }
```

For imports, `percent = completedFiles * 100 / totalFiles`, using integer division.
The example is 2 finished files out of 3. Updates and reads synchronize on the
session's `ProgressInfo` object, so workers cannot lose increments.

100 means all files finished their processing attempts. `aliveStatus` and
`message` signal failure independently of the counter:

| Case | aliveStatus | message |
| --- | --- | --- |
| Initialized / processing with no reported error | true | null |
| All files finished | false | existing error message, or null |
| Session missing or already closed | false | null |
| Empty file | false | EMPTY_DATA |
| Outer loader exception or exception escaping the transactional call | false | INTERNAL_SERVER_ERROR |
| Missing principal or domain | false | null (an existing error message is retained) |

`terminateSessionInfoStatus` sets `active=true`, `aliveStatus=false` and the
provided message under the same session lock used for counting and polling.
Successful files never reset error fields. Reaching 100% also sets
`aliveStatus=false`, even when processing finished without errors. Later reported errors replace the
message; a missing principal/domain does not clear an earlier message. A result
may therefore be `percent=100, aliveStatus=false, message=EMPTY_DATA`.
As in the original loader, its inner batch-save catch only logs and does not
change the two fields. Invalid records collected in an output log also retain
the original behavior. A single file finishing or creating session metadata
cannot mark the whole upload complete.

Polling retains import counters while files are still processing. Once all files
have finished, the next poll captures the final percentage and failure fields,
removes that session from `sessionMap`, and returns the captured result. This
also closes completed sessions containing failed files. The frontend should save
the final response and stop polling when it receives 100%; aliveStatus is false
for that final response. Subsequent polls return percent 0, aliveStatus false,
message null and never query metadata.
If no final poll occurs, the entry stays in memory; there is no TTL or persistent
aggregate progress. Use a fresh session ID for each upload, especially overlapping uploads.
LOAD and ROLLBACK polling share the guarded ratio calculation (0..100) and
completion handling; zero totals return 0 without dividing by zero.

## Counting logs

INFO logs provide filenames and ordered counter totals:

```text
Cell import started: sessionId=cell-import-001 completedFiles=0/3
Cell import file finished: sessionId=cell-import-001 file=a.txt completedFiles=1/3
Cell import file finished: sessionId=cell-import-001 file=b.txt completedFiles=2/3
Cell import file finished: sessionId=cell-import-001 file=c.txt completedFiles=3/3
Cell import finished: sessionId=cell-import-001 completedFiles=3/3
```

The final progress poll also logs `Cell import session closed` with the session
ID, file totals, aliveStatus and message when it removes the entry.

Finish lines are emitted under the counter lock. Escaping per-file exceptions
also log the session ID, filename and stack trace. Empty data and missing
principal/domain are logged and update the failure fields above. Completion is
still counted only by the worker.

## Example

```bash
curl -X POST 'http://localhost:8080/api/cell_info_imports' \
  -F 'sessionId=cell-import-001' \
  -F 'insertOption=1' \
  -F 'numOfThread=3' \
  -F 'files=@cells-a.txt' \
  -F 'files=@cells-b.txt'

curl 'http://localhost:8080/api/progress?sessionId=cell-import-001'
```

## Loader behavior and configuration

The file/filter/load/log flow follows the supplied screenshots. Database helpers
remain explicit mocks in `MockCellImportGateway`: no real cell data is inserted.
The mock GeoNetZone option is 2. The fallback loader still reads original bytes,
while local-infile mode uses the filtered intermediate file. Inner batch-save
exceptions are logged by the existing loader. Shared session metadata and output
log filenames remain unchanged; duplicate input names can collide.

Each file saves its own metadata entity and retains the entity returned by
`save()` for subsequent updates. Do not query a single entity by the shared
`sessionId` after saving: a real database can contain multiple metadata rows for
one upload and throw `NonUniqueResultException`. Polling reads only `sessionMap`;
it does not perform a single-result metadata query. The mock gateway still keeps
only the latest metadata per session, so it is not a substitute for persistence
integration tests. A regression test makes single-result lookup throw and checks
that ten files finish by updating their own saved entities without calling it.

Configuration:

- `app.cell-import.input-directory`: `target/cell-import/input/` by default.
- `app.cell-import.output-directory`: `target/cell-import/output/` by default.
- `app.cell-import.local-infile-active`: `false` by default.
- `app.cell-import.mock-zone-ids`: `1,2,3` by default.

The existing task executor handles async groups. Uploaded artifacts are not
automatically deleted.

Tests cover grouping, async response timing, file completion including failures
and early returns, retaining the same map entry across files, no increments
inside the loader, repeated polling, session isolation, and concurrent counts
with ordered logs reaching the expected final total.
