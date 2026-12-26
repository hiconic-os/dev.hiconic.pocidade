# Empty versions and transfer diagnostics

GitHub's complete catalog remains authoritative for sync inventory. Part enumeration is batched
and retained as restart checkpoints. If a known version has no payload files, one targeted fresh
GraphQL check bypasses the cached page. A well-formed, still-empty response is a coordinate warning;
malformed responses, authentication failures, unsafe paths and checksum failures remain errors.

Prefill examines the remaining versions and completes with a visible warning count. The immutable
selection retains the affected coordinates and warning text until history is deleted or expires.
A warning is not evidence that the upstream version is really empty, nor proof of a copied version.
Takeover copies the reachable versions but cannot become native while these warnings remain.
Resuming a blocked takeover retries its warned entries and keeps successful file checkpoints.
A later fresh sync can retry warnings from an already completed prefill.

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
