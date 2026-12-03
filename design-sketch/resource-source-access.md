# ResourceSource access and the replica-local payload cache

`ResourceSourceAccess` is the single internal entry to payload reads, storage and
reclamation. Repository authorization and revision checks precede it. Public API
models, repository paths and ResourceSource locators do not expose cache state.
Native/proxy physical owners choose `Repository.useFileCache`; views/composites use
the selected owner's setting. The authoritative local-app payload store remains
JDBC blobs. Search, metadata and operation state stay in the same database.

## Independent operations and dependent source composition

One `PayloadAccessBudget` per browser/replica covers read streams and short
store/delete operations. Acquire before entering the resource backend, release
on EOF, close or failure. Slow uncached clients retain a lease; cache hits do not.
Waits have a timeout and preserve interruption. No repository orchestration,
view resolution or cache decision holds a resource lease.

An explicitly marked `dependentAccess` is allowed to share its parent's lease.
The marker describes a known source-composition use case, not an inference from
Java call-stack depth or the fact that a thread is reused. Storing a Resource can
consume another ResourceSource as input and is explicitly marked accordingly.
The thread context exists only during backend evaluation and stream callbacks;
streams restore their captured lease when read or closed on another thread.
Children retain the lease after the parent closes. Unmarked nesting and an
attempt by a thread to wait on its own still-open resource stream fail fast.
No internal lock is held across a semaphore wait.

The budget counts independent operations, not physical connections. Explicitly
nested storage experts may need extra connections. Configure DB pool headroom
(local demo: pool20, resource budget10); do not declare arbitrary orchestration
as dependent or rely on exemptions to support unbounded connection nesting.

## Admission rather than probation copies

Every actual stream open records one access, including misses, disabled-cache
reads and range reads. No counts per chunk, metadata lookup or retry-free stream
creation. A bounded in-memory history also retains statistics for nonresidents.
Counters halve per configured time epoch and saturate; old popularity is not
permanent. There is no timed file expiration or scheduled cache reshuffling.

First accesses do not write payload files, even with unused capacity. At the
minimum access count, a full read can reserve space and tee synchronously into a
temporary file while it streams to the caller. No eager spool, read-ahead,
asynchronous queue or full-resource heap buffer. A concurrent fill for the same
content never makes another reader wait: that reader uses the backend normally.

Admission under pressure considers at most256 LRU entries, ranked by aged access
count per byte. Pinned entries are ineligible. The candidate's count must exceed
the SUM of the displaced counts by the configured margin; equal utility retains
the current files. This conservative, bounded heuristic intentionally bypasses
admission when replacement is not demonstrably useful. A repeatedly requested
working set larger than capacity therefore need not rotate the entire cache.
Large candidates must justify all the entries they displace. It is not an optimal
prediction of future traffic, and cache size still limits the achievable hit rate.

## Streaming, accounting and failure

Resident files plus reserved temporary-file sizes never exceed the configured
logical-byte budget (filesystem allocation/metadata overhead is additional); resident plus in-flight entry count is bounded separately. Reservation
happens before opening the backend. Downloads pin files until EOF/close, so eviction
does not hide open-file disk usage. No space means direct delivery, not waiting
for disk space while holding a backend connection. Oversized resources bypass
admission. Files are reclaimed only for admission or invalidation, not merely
because their score has aged.

Only bytes consumed by the caller are copied. Complete size/SHA-256 verification
and atomic rename publish an entry; exact-length readers need not perform an
extra EOF read before close. Partial consumption, cancellation, checksum mismatch
or write failure discards the cache fill without making a healthy backend stream
fail. Cache failure is not an upstream checksum-verification substitute: ingestion
verification remains unchanged. Cache hits verify the full file while read and
invalidate corrupt entries; callers retain the usual checksum headers.

Range misses retain the backend's native range operation and do not populate a
full file. Warm ranges are served from the local file. Small previews normally
abort an incomplete fill; metadata/descriptor consumers that read the complete
payload can populate it.

The directory is exclusive to one process/replica (a local ownership file lock,
not a distributed content lock). Completed files survive restart. Startup drops
abandoned temporary files, indexes completed files within the current budget and
seeds conservative baseline usage; the detailed statistics remain disposable.
Cache shutdown defers directory ownership release until active files/fills close.
Storage reference counting/GC and Platform locks remain authoritative; unused cache
copies are harmless and cannot be reached without current repository authorization.

## Initial configuration

- `payloadCacheDirectory`: local writable directory, separate per replica.
- `payloadCacheMaxBytes`: 10GiB hard payload-file/reservation budget.
- `payloadCacheMaxEntries`: 50000 files plus fills.
- `payloadCacheHistoryEntries`: 100000 counters, at least maxEntries.
- `payloadCacheMinimumAccesses`: 3; no first-use admission.
- `payloadCacheStatisticsHalfLifeSeconds`: 3600; integer counters halve per epoch.
- `payloadCacheAdmissionMarginPercent`: 25; stable ties retain residents.
- `maxConcurrentPayloadAccesses`: 10 independent backend operations per replica.
- `payloadReadWaitSeconds`: 30; acquisition timeout, not a download deadline.

These starting values are configurable, not measured Proventem optimums. Assess
hit rate, backend bytes, fill aborts and real working sets before tuning them.

## Maven browsing follow-up

The DB lacked physical composite coordinate indexes despite CompoundUnique model
metadata. Explicit CompositeIndex metadata now describes them and fingerprinted
DbUpdateStatement metadata creates nonunique coordinate indexes for Artifact and
NamedPart using mapped table/column macros (H2/PostgreSQL syntax). Named Maven paths
now constrain ancestor group candidates by artifact/version/filename instead of
loading every sibling in the group. Higher folder browsing omits loading Parts
when permissions and repository filters can be decided from coordinates; any
part-specific rule/filter conservatively retains full checks. Version/file paths
still load their parts. Repository Browse opens a new browser tab.

### Hibernate graph fetching

`RepositoryGraphLoader` uses `tribefire.extension.hibernate:hibernate-graph-fetching`
with the existing HibernateContract persistence/SessionFactory. Plans are cached;
each request uses its own FetchBuilder and PersistenceGmSession, no fetch parallelism,
and SQL bulks of200. Repository policy/nature graphs are loaded for the selected
repository and its delegation dependencies, global policies separately. Exact-name
scopes do not initially query every repository. Visibility-only part plans avoid
checksums/source locators; detail plans include checksums and locator metadata. The module uses HibernateSessionFetchQueryFactory and FetchParallelization.NONE explicitly.
Graph merge suspends session history; a test verifies no pending writes. The
resource payload table is not part of the graph. Folder coordinate scans use
SelectQuery/ListRecord projections in bulks of1000; parts are fetched only when
the path or part-specific policy needs them.

Pure graph-backed browse queries use `queryDetached()` for repository policies,
coordinate records and path part batches. Their declared graph profiles populate
all required references and collections directly on detached entities, avoiding
session merge/history work. Mutation scans and entities to be deleted remain
managed. Tests assert detached policies/parts, unchanged read-session history and
visibility through a composite with type-specific rules.

Graph profiles explicitly use `buildPolymorphic()` for repository and part roots. The existing `build()` intentionally retains an exact root; configuring descendant polymorphy alone does not select root-subtype fields. This distinction matters for legacy VirtualRepository and for NamedPart/RepositoryMetadata. General graph fetching now preserves prefetched data, including empty maps and nulls, instead of clearing or refetching it; cross-branch reference hints can reuse registered objects. See GM graph-fetching README and local commits a5f84eca/c6f7d6dd.
