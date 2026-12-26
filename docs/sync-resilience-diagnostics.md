# Empty versions and transfer diagnostics

GitHub's complete catalog remains authoritative for sync inventory. Part enumeration is batched
and retained as restart checkpoints. If a known version has no payload files, one targeted fresh
GraphQL check bypasses the cached page. A well-formed, still-empty response is a coordinate warning;
malformed global catalogs, unsafe inventory paths and failures to persist checkpoints remain operation errors. Individual reflection/transfer/checksum/metadata failures are retained per version and do not stop the remaining work.

Prefill examines the remaining versions and completes with a visible warning count. The immutable
selection retains the affected coordinates and warning text until history is deleted or expires.
A warning is not evidence that the upstream version is really empty, nor proof of a copied version.
Takeover copies the reachable versions but cannot become native while these warnings remain.
Resuming a blocked takeover retries its warned entries and keeps successful file checkpoints.
A completed sync with retained warnings can be resumed directly; successful work is not repeated.

The Diagnostics tab displays bounded cumulative phase counts, summed work time and averages,
HTTP status counts (including redirects, 403, 429 and server errors), Retry-After occurrences,
checksum source and downloaded payload bytes. It separately measures payload-body download,
verification, resource storage (S3 where configured), storage lock wait and commit. Nested and
parallel durations overlap and must never be summed into elapsed runtime. Backend storage timing
includes its resource-access budget. Existing successful-file counts are not network-request counts.

Counters begin when this instrumentation is deployed. They are restored from a bounded text
snapshot and updated in existing operation heartbeats plus final checkpoints, without PostgreSQL large-object allocation or a new DB
write per request. A crash can lose the last heartbeat interval of diagnostic counters; transfer
checkpoints remain authoritative. Context is bound explicitly in coordinator/part workers and
removed before pool thread reuse. Metrics contain fixed names/counts/durations, no credentials,
headers, upstream URLs or payloads. Optional existing JFR events remain available for deeper analysis.

Status polling keeps expanded technical details open when the reason's visible identity/cause tree
has not changed. A materially different failure collapses the old details.

The operation timeline is one chronological sequence, oldest first and current work last, including
resumptions. Historical counters stay frozen; continuation never hides prior steps in another panel.

Sync does not guess group-level `maven-metadata.xml` paths: these describe Maven plugin prefixes,
not artifact versions. GitHub rejects such paths with HTTP 422. Artifact-level version catalogs and
version-level snapshot metadata remain in the sync. Older persisted plans skip only their explicitly
optional, generated group-metadata entry; advertised payloads are not suppressed.

## Transfer failures and retry

Each failed path retains its complete typed Reason graph in a bounded document on the selection row.
A filtered Warnings tab lists artifact, exact version and failed paths; the detail dialog loads the complete causes for one exact coordinate. The timeline shows a compact warning count.
Failed bytes never become successful file checkpoints. A completed sync with warnings retains its
workspace and offers Resume, which retries only affected versions and unfinished paths. Successful
siblings and inventory pages are retained. The normal history deletion/expiry removes these documents.
Takeover remains a proxy until all warned work succeeds and final inventory verification converges.

A per-run shared circuit stops after ten upstream network/service failures without an intervening
observed successful HTTP response (including a valid HTTP 404). Cache hits do not reset this circuit.
Pause, shutdown, cancellation, expired ownership, configuration changes and failure to persist warning
bookkeeping still stop safely. Unexpected causes use sanitized correlated diagnostics. Failure documents
are capped at 1 MiB per version; inability to retain an error is a resumable infrastructure failure.

GitHub sometimes derives groupId/artifactId in generated metadata by splitting a flattened dotted
package name at the last dot. Dotted artifactIds can consequently have the wrong boundary in XML.
Only explicitly GitHub sources can normalize this GA-only mismatch, only when the flattened names
match exactly. The requested path remains authoritative for storage and authorization; other
coordinate mismatches, malformed XML and external entities stay rejected.

Schema change: one nullable `RepositorySyncItem.transferFailures` VARCHAR(1048576), verified with
JDBC metadata. Existing rows need no backfill and existing checkpoints remain usable. This is not a
PostgreSQL large-object/CLOB field, and no existing document or payload mapping is altered.

The original authenticated GitHub bytes and their verification hashes remain unchanged. Metadata
projection emits the correct identity using the requested address and authenticated GitHub provenance;
this continues to work after takeover. Local uploads receive no such exception. Provenance is part
of the metadata materialization cache fingerprint.
