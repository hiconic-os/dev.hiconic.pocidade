# Metadata freshness and cursor protocol

Pocidade exposes the same change API for stored and virtual Maven repositories. A virtual repository combines delegate changes into its own view; it does not expose or compare upstream sequence numbers.

## Protocol

`OpenResolutionScope` (`POST /api/v1/pocidade/freshness/scopes`) takes a repository name, optional previous cursor, page limit, and `transitive`. It returns a bounded-lived scope token, expiration, and first change page. `GetRepositoryChanges` (`GET /api/v1/pocidade/changes`) continues pagination. These are also regular modeled requests in the `pocidade` web-rpc domain.

Each page contains changed coordinates, deletion indication, an opaque `nextCursor`, `hasMore`, and `completeInventory`. Changes are invalidation hints rather than a promise that content can be downloaded. The virtual view conservatively turns delegate deletions into updates because another delegate may still provide the artifact. A proxy makes the inventory partial. An absent coordinate never excludes a repository.

Pagination pins a high-water mark. New commits appear after completing that page series. The authenticated encrypted cursor binds the journal epoch, repository selection/policy, roles, and positions. It survives a service restart; invalid or policy-incompatible cursors return `RepositoryCursorInvalid`. `startAtHead` supplies a current checkpoint without historical replay, for empty caches or after a conservative metadata rebase.

The `resolutionScope` property travels through PrepareResolution, metadata inventory, and BulkDownload. Maven HTTP also accepts `X-Pocidade-Resolution-Scope` and the `resolutionScope` query parameter. Scope tokens are never authorization: every content request still checks current permissions. Expired/lost tokens and changed policies return `FreshnessScopeExpired`. Scopes currently live in a bounded per-process registry (default 10,000, lifetime 300 seconds); a clustered deployment needs affinity or shared scope state.

## Refresh rules

* Existing non-metadata parts are immutable cache entries, including snapshot-addressed files under the current repository contract.
* Unindexed metadata revalidates on each standalone access, or once per explicit scope. Conditional HTTP validation is used where possible.
* Index-backed metadata revalidates directly for standalone access. A transitive scope refreshes each source once and uses its invalidations to refresh only affected cached metadata.
* `sealed` on a stored repository or delegate freezes existing metadata on that branch. Missing content may still be fetched. A shared owner remains mutable if another eligible branch is mutable.
* Pinned downloads with an expected revision read already inspected bytes without a second upstream validation. Revision and security checks still apply.

Proxy metadata XML remains authoritative for its versions. Previously cached proxy artifact records cannot resurrect versions removed from the upstream metadata. Native artifact records contribute to generated metadata.

## Upstream sources and journal

`ArtifactIndexChangeSource` accepts either a fixed gzip index path or the modeled artifact coordinates/range. Its checkpoint tracks that source's version and sequence. `PocidadeApiChangeSource` uses an endpoint and logical repository name, opens an upstream scope, drains its cursor pages, and commits the checkpoint only with the corresponding local invalidations. Unchanged sources do not append duplicate invalidations. Each source retains its own checkpoint; the local transactionally monotonic journal supplies outward ordering.

The initial journal snapshot covers existing published artifact and metadata records. Managed proxy fetches and part deletions append changes in their mutation transaction. Any future native publishing implementation must append through the same journal contract. Raw database/Explorer edits are not currently mutation events and are not automatically captured after the initial snapshot. The current Maven servlet still does not implement publishing.

The journal currently retains history without compaction. Scope state is ephemeral; journal, source checkpoints, cursor secret and epoch are persistent. Administrative database rollback/replacement requires client rebasing; there is no retained-cursor lifetime guarantee across restoration of an older database snapshot.

## mc integration

The generic optional `RepositoryBootstrapExpert` owns startup synchronization for a repository. The default remains legacy probing and index synchronization. The native Pocidade expert opts into cursor synchronization without adding Pocidade checks to generic bootstrap code. Offline behavior remains unchanged.

Bootstrap reads committed deltas without forcing upstream refresh. A transitive operation later opens a scope and refreshes sources. A standalone metadata request opens a non-transitive scope. The operation-local expert carries that token through preparation, inventories and bulk transfers.

The cache checkpoint is stored under `.pocidade/<binding hash>/cursor`, protected by the normal filesystem lock supplier and replaced atomically after successful invalidation. Only affected `maven-metadata-<alias>.xml` files receive the established invalid marker; POM/JAR bytes are preserved. Missing/invalid cursors mark existing metadata conservatively and resume at the head. An empty cache immediately starts at the head, avoiding historical replay and thousands of nonexistent-file locks.

This API replaces artifact-index-based invalidation for native Pocidade consumers. An outward synthetic `artifact-index` is not planned: Pocidade consumers use the cursor API. Artifact-index remains an inbound adapter for GitHub Packages delegates. Release views remain deferred.

## Plain JSON example

For a direct Web-API POST, send a JSON body and explicit options (plain JSON deserialization does not supply the Java request factory's initializers):

```json
{"repositoryName":"demo-open","transitive":true,"limit":200,"startAtHead":true}
```

Send `Accept: application/json` and `Content-Type: application/json`. Then pass the returned `token` as `resolutionScope` or `X-Pocidade-Resolution-Scope`. The typed mc client supplies all modeled defaults itself.

## Verification (2026-11-20)

75 Pocidade Java tests, 16 focused mc tests (bootstrap, OperationContext, bulk enrichment), and 47 UI tests pass. NativeMcRepositorySmoke, NativeBulkTransportSmoke and BulkDownloadSmoke pass against the rebuilt local app using its existing H2 database. The external changes API and scope POST were checked, followed by Maven metadata GET using both header and query token; an invalid scope returned HTTP 409 with FreshnessScopeExpired. New persisted fields tolerate null from schema upgrades: sealed=false, metadata validation unknown.

## Audit against lazy metadata validation (2026-11-29)

Agreed behavior: change discovery updates the overview and invalidates existing
metadata logically; it must not prefetch affected artifact metadata. Directory
listings may query and merge upstream information live. Accessing an actual
version directory or metadata is a demand point for validation, subject to the
selected scope/sealing policy.

Current implementation findings (not a completed implementation of that policy):

- RepositoryChangeSources.refresh reads only the feed and, for a ranged index
  address, the index artifact's own version metadata. save records external
  invalidations in RepositoryJournal; it does not call ProxyCache.ensure for the
  affected artifacts. A regression assertion now checks that a changed index
  does not increase the artifact metadata request counter before metadata access.
- MavenInventory enumerates locally represented artifacts/named parts. Index
  membership is an eligibility predicate, not a remote directory enumerator.
  Current listings therefore do not generally expose unfetched upstream content;
  previous descriptions of a full live upstream listing merge were too broad.
- ProxyCache.ensure explicitly skips paths ending in '/'. A version-directory
  listing is consequently not yet an upstream metadata validation point.
- Composite ownership selection in ArtifactBrowser.route can fetch GA metadata
  when fetch is enabled and no known finding establishes ownership. With fetch
  disabled it can still materialize/read cached metadata to select a delegate.
  This is separate from listing potential synthetic outputs and can add work.
- RepositoryFreshness.fresh applies the unscoped mutable TTL before checking an
  indexed source's external sequence. Thus an unchanged index does not by itself
  preserve expired metadata for unscoped accesses. Transitive indexed scopes do
  use the external invalidation sequence to reuse unchanged metadata.

No background-refresh strategy was introduced by this audit. Live directory
reflection, demand validation and change-feed freshness need separate mechanisms;
plain Maven upstreams may not offer a complete directory reflection at all.

## Shared artifact-index catalog (2026-11-29)

The versioned coordinate catalog is now retained as a verified compressed resource
on RepositoryUpstreamState (indexSource/indexSha256). No persistent Artifact rows
are created from that catalog. The existing GA membership snapshot and journal
remain the resolver's responsibility/change-discovery mechanisms.

A bounded per-replica cache parses resources into immutable coordinate lists.
Public directory scanning combines transient catalog coordinates with physical
content, applying repository/view filters and normal browse permissions. Internal
Prepare part inventories bypass this coordinate expansion. The catalog is not a
new resolver prefetch trigger and is not counted as stored artifact/part ownership.

Unscoped browsing rechecks indexed sources within their configured fixed freshness
window; scoped reads use the admitted source refresh. Unchanged index versions or
304 responses retain the resource. Candidate snapshots are verified before storage;
reference and feed checkpoint move together under the shared mutation lock. A
concurrent committed refresh is not overwritten. Failed replacement retains the
previous snapshot. Old resources have a persisted reclamation list; failed deletes
are retried. Readers racing replacement retry against the current source. Replica
catalogs are keyed by content digest, so new snapshots cannot reuse stale lists.
Repository deletion retires its snapshot as well; pending retired deletion states
are revisited during subsequent change-source activity.

This exposes indexed groups/artifacts/versions, not an invented part inventory.
Remote per-version part reflection remains a separate requirement. No GitHub HTML
or GraphQL traversal is required just to enumerate indexed coordinate folders.

Snapshot payload access and bounded catalog parsing are encapsulated in
RepositoryIndexSnapshots. Initial publication remains synchronous; cleanup is
tracked separately so a failed deletion does not invalidate the new snapshot.
JFR phases distinguish index.snapshot.verify/store/materialize/delete and
source.checkpoint from upstream source.read.

Initial measurements: isolated tiny-index tests recorded median store ~1.03 ms,
payload delete ~0.60 ms and checkpoint ~6.11 ms. A cold local application request
against the real configured index recorded two upstream reads totaling ~2015 ms,
verification ~18.6 ms, resource storage ~81.1 ms, checkpoint ~77.8 ms and catalog
materialization ~42.1 ms. These are local startup observations, not S3 benchmarks.
They do not currently justify asynchronous publication. Remote storage deployment
may warrant moving retired payload reclamation off the response path first.

## Request-local routing and hot-path freshness

Fresh cached metadata is checked before acquiring a proxy flight or constructing a
new policy/session graph. Explicit refresh and checksum verification still use the
locked recheck when required. The read lease is checked even for sealed metadata.
Aggregation continues through all eligible delegates when one contribution is fresh;
that contribution does not suppress updates from the remaining delegates. This does
not renew metadata validation timestamps or extend the implicit freshness window.

Each thread-confined read scope can memoize up to 1024 successful artifact-family
selections. Keys include entry repository, group/artifact, fetch policy and catalog
routing mode. The existing selection algorithm is family-based, not version-based.
Forced refresh and verification bypass this memo. Failed/empty selections are not
stored. Returned scopes are lightweight defensive copies, never the stored snapshot.
Memo state lives only for the request/read batch, not for the freshness token's lifetime.

Actual upstream writes/revalidations and local/cluster cache notices advance a
browser-local routing epoch; in-flight work cannot publish a selection into an older
epoch. Policy/container changes additionally advance a policy epoch. Existing read
batches then reload the policy context: unscoped reads apply the current policy and
explicit tokens must validate against it again. Global RepositorySecurity container
edits are included in commit notices, including changes to its rule list itself.
The durable journal and normal admission checks remain responsible across requests
and replicas; this memo is not a new distributed cache or a substitute for them.
