# Bulk transfer — first executable slice

Implemented in `pocidade-api-model`, `pocidade-rx-module`, and their existing descriptor/build setup.
This is an independent transfer operation, not another dependency resolution.

## Request

`BulkDownload extends RepositoryContentRequest` (optional authorization):

- `repositoryName`: logical native, proxy or virtual repository.
- `entries`: 1–2048 `BulkDownloadEntry` values. Prepare advertises this limit;
  clients without an advertised capability retain the legacy 256-entry bound.
- `maxBytes`: total byte budget, defaults to 1 GiB, maximum 8 GiB.

Each entry contains a **RepositoryPartAddress**, one CallStreamCapture with a
unique globalId, and optional expectedRevision / expectedSha256. ArtifactCoordinates
contains groupId, optional artifactId and optional exact version, and can be shared
between entries. The request's repositoryName remains the logical repository.

Two disjoint address types avoid conflicting filename/classifier fields:

- ConventionalRepositoryPartAddress: versioned scope, classifier, type, optional
  resolvedVersion for a timestamped snapshot filename.
- NamedRepositoryPartAddress: group/artifact/version scope plus an exact filename.
  Null version covers artifact metadata; null artifactId/version covers group metadata.

RepositoryPartAddresses validates and translates these models at the existing Maven
path boundary. Paths are derived server-side diagnostics, not request identity. The
response also echoes the structured address. No client filesystem path is transmitted.
There is no legacy request-path fallback in this prototype contract.

The client selects missing parts before calling this API. It need not submit the
resolution graph again. Duplicate addresses are allowed, duplicate capture IDs are not.
Structural errors reject the entire request before any captures are opened.

## Server and response

`RepositoryProcessor` routes to `BulkDownloadService`. Each entry goes through the
existing logical inventory and `DownloadRepositoryFile` API with the original caller
context. Virtual delegate selection, filtering, proxy fetching, public/private rules
and generated metadata therefore use the existing behavior. There is no new bulk
permission that bypasses individual downloads.

The server pins each download to the requested revision, or to the revision observed
while inspecting that entry. Without an explicit expected revision this is per-entry
consistency, **not** a frozen snapshot of the earlier graph resolution.

The first implementation streams entries sequentially, using a 64 KiB buffer and
existing resource streams. It calculates SHA-256 while sending, verifies declared
size, stored SHA-256 when available, and caller-supplied SHA-256 when provided.
It does not assemble a bulk archive or a whole-batch byte array. Initial per-file
inventory/download lookups remain; batched storage lookup is a later optimization.

`BulkDownloadResult` has one ordered `BulkDownloadEntryResult` per requested entry:

- `captureId`, `path`, selected `revision`;
- streamed `size`, computed `checksums.sha256`;
- `transferred` and optional modeled `failure`.

`complete` means every entry succeeded. Existing failures (including missing
credentials, forbidden, not found, stale revision) retain their Reasons. Streaming,
size, checksum and budget failures use `BulkTransferFailed`. Failed entries do not
prevent later entries from being attempted; their already-streamed bytes consume
budget. A broken HTTP connection can of course prevent the remaining batch/result
from reaching the client.

Captures may be closed despite failure. **Close is never permission to commit.**
Computed hashes are sent in the final modeled result, keyed by capture ID. They do
not need to be known in a multipart header before the stream starts.

## Wire and receiver

Use the existing **Web-RPC** endpoint and its multipart capture binding. No new
servlet, custom response decoder, or resource-based response is needed. This first
capture contract deliberately has no generic Web-API/Swagger route: it requires
Web-RPC capture semantics, rather than promising equivalent plain JSON behavior.

The prototype `BulkDownloadSmoke` demonstrates receiver ownership:

1. Acquire a file lock and associate a capture ID with a local destination.
2. Its OutputStreamProvider opens a sibling `.part` file with a digesting stream.
3. Receive directly through the existing Web-RPC client.
4. After a successful final response, check per-entry success, size and SHA-256.
5. Atomically move the verified temporary file to its destination while holding the lock.
6. Clean up temporary files and release locks on failures.

The smoke test configures a StreamPipeFactory that throws on *any* call. Three real
HTTP downloads (including unversioned metadata) succeeding therefore verify no client StreamPipe allocation or second
payload copy on this path. It uses a temporary directory, not the mc local cache.

## Reproduce locally

Build reason model, API model, RX module and local app in that order with `hc install`.
Start the assembled app with `pocidade-local-app/demo/run-local.sh`; retain its existing
external H2/user configuration. The public `demo-open` fixtures must already be present.

From `pocidade-rx-module-test`:

```sh
hc compile
hc test
java -cp 'build:dist/testReports/manifest_classpath_helper.jar' \
  dev.hiconic.pocidade.demo.BulkDownloadSmoke
```

An optional first argument replaces `http://127.0.0.1:8097/rpc`.
The test is read-only against the server and deletes its temporary local payloads.
The existing 38 backend cases plus four bulk cases and three address-validation cases pass. The four new cases cover
real BLOBs/virtual delegates, file locking and atomic commit, per-entry policy/missing/
revision failures, duplicate capture IDs, total byte budgets and checksum mismatch.

## Next slice

Integrate with mc's actual cache locking/commit contracts instead of promoting the
smoke receiver into a second cache implementation. Add part selection/manifest data
to bridge the graph response and missing-part calculation, with stable revisions for
mutable content. Then test interrupted transport/retry, concurrent cache users and
real artifact volumes. Parallel upstream acquisition and bounded concurrent requests
can follow measurements; they are not part of this first implementation.

## Proposed mc orchestration (not yet implemented)

One deduplicated work queue, keyed by mc's canonical cache target/content identity,
feeds a configurable maximum of five concurrent BulkDownload calls. Build bounded
batches from ready work, limiting both part count and estimated bytes when available.
Dispatch the next batch when a slot becomes free; avoid five rigid partitions or
one huge batch. Five is an initial concurrency setting to measure, not a throughput
guarantee. Reuse a pooled HTTP client; do not multiply five calls by additional
unbounded client/server worker pools.

Before dispatch, a batch worker nonblockingly claims existing mc cache locks for its
candidate parts and rechecks validity under each claim. Valid entries are done, busy
entries are deferred, and only claimed missing/stale entries are submitted. Do not
block acquiring one lock while holding other claims. Avoid global or repository-wide
locks and retain ownership/thread semantics of the actual mc lock provider. Claims
last through receipt, validation, commit/cleanup and are then released. mc currently
uses ManagedFilesystemLockSupplier and .lck coordination; this prototype's FileLock
receiver must not become a competing production mechanism.

Acquiring a lock only when a capture opens is a possible fallback, but never wait on
a contested lock inside the HTTP decoder. If a valid file already exists, discard
that capture to a sink while draining it. If the claim is busy, drain/discard and
recheck later. The request is already in flight, so local skipping cannot eliminate
its network traffic. Throwing/cancelling one sink can abort other entries in the call.

Commit independently validated successful entries even when other entries failed.
Retry only unresolved work with a retryable typed cause, fresh captures and streams,
bounded attempts, exponential backoff/jitter and an overall deadline. Recheck cache
state before every retry. Missing/forbidden/invalid requests normally terminate that
entry; revision conflicts require replanning, not replay with the same expected value.
Transport interruption returns unconfirmed entries to the queue; it must not publish
unverified files. Lock contention is deferred local work, not a failed network attempt.

Current BulkTransferFailed is deliberately too broad to classify all retries safely:
add typed distinctions for transport/upstream availability, integrity, budget and
other permanent failures before enabling an automatic production retry loop. Avoid
parsing Reason text or multiplying retry budgets across HTTP, bulk and mc layers.

## 2026-11-20 — Phase 3: native enrichment bulk transfer

Phase 3 now has an executable normal mc path, not only a protocol adapter. No commit,
push or artifact publication. mc-api/mc-core/pocidade-mc-client installed locally.

BasicPartEnricher runs all enrichment experts first, deduplicates physical parts and
retains original custom keys and mandatory/optional flags. Optional scope downloadAll
and context overloads preserve legacy managers/scopes. Mixer BulkPartResolver uses shared
candidate availability/filter/order logic. BulkArtifactDataResolver receives only selected
cache transfers. Earlier unresolved ordinary candidates are never bypassed; those requests
stay on the standard parallel path. No-capability configurations keep the original
scheduling and event path, avoiding artificial overhead in the Maven-HTTP baseline.

Successful transfers become normal cache-backed resolutions. Bulk NotFound rejects that
candidate within the operation and continues normal fallback; permanent known-available
failures are retained. Every request has one enqueue/processing/processed lifecycle;
existing transfer-progress events remain active. Classpath traversal and final enrichment
now retain the same marked operation state so prepared inventories are reused.

Pocidade groups payloads by expected size into at most five concurrent calls. The endpoint
payload-client limits (256 entries / 8 GiB) can require further waves. Descriptor
bulks instead use the advertised entry bound plus a 32 MiB byte budget and verified
local-cache reuse before grouping. Manifest/receipt SHA-256 and size
are verified before atomic commit. Locks are acquired at capture opening; busy targets
drain/discard, then wait outside the decoder. Owned locks are released before waiting on
other producers. Successful entries survive failures; only eligible unconfirmed subsets
retry (three attempts, 150-second retry window, not a hard in-flight HTTP deadline).
The limit is per bulk invocation, not a global quota across independent callers.

Validation: 65 Pocidade cases and 50 targeted mc cases pass. New tests cover complete
expert evaluation before transfer, legacy scopes/resolvers, custom keys/deduplication,
context continuity, lifecycle events, ordinary-repository priority, bulk NotFound fallback,
Forbidden without retry, busy captures, and integrity failure retrying only its subset.
The 12-file case uses five initial Bulk calls plus one single-entry retry; unaffected
files transfer once. Actual HTTP proofs all pass against the existing local :8097 app:
- NativeMcRepositorySmoke: normal Wire/classpath path, ranged dependency, alias metadata,
  normal JAR cache and download events, deliberately unusable Maven body URL.
- NativeBulkTransportSmoke: 12 captures to separate temporary destinations via the real
  native parallel transport; public fixture only, server data unmodified.
- BulkDownloadSmoke: three structured captures including unversioned metadata, no client
  StreamPipes, hash/size validation and atomic commit.
Logs: /tmp/mc-bulk-regression.log, /tmp/pocidade-bulk-tests.log,
/tmp/pocidade-final-{NativeMcRepositorySmoke,NativeBulkTransportSmoke,BulkDownloadSmoke}.log.

Contract documentation: git/com.braintribe.devrock/mc-api/BULK-DOWNLOADS.md.
Remaining benchmark prerequisite: upstream change-source runtime and synthetic/partial
virtual artifact-index integration. No timing benefit has yet been quantified. Unknown
ordinary prefixes deliberately remain single downloads in this first conservative pass.
The existing local app did not need redeployment for these client/core HTTP checks.
