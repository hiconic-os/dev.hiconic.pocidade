# Repository working set and invalidation

The database remains authoritative. Each application replica keeps detached physical repository records, part descriptors and ResourceSource locators in a bounded working set. It holds no resource payloads, credentials, caller permissions or persistence sessions. Composite and view entry points reuse the same physical records. Returned models are copied so readers cannot mutate shared state.

Configuration in `PocidadeConfiguration`:

- `repositoryWarmupMode`: `disabled`, `onDemand` (default), `structure`, or `full`. Full additionally parses stored POMs and metadata; it does not download upstream content or preload JAR payloads.
- `repositoryMemoryMaxEntries`: 200000 entity units by default; a cache value is charged for its artifact and part descriptors. This is an approximate structure budget, not a JVM byte limit.
- `repositoryWarmupBatchSize`: 500, at most 10000; graph fetching hydrates descriptors in bounded SQL bulks.
- `repositoryWarmupBlocking`: false; optional background warm-up reports phase, processed count, total, capacity limit and failure through the admin API.
- `repositoryInvalidationBatchMillis`: 25. This bounds multicast frequency without delaying local invalidation.

Warm-up only covers physically stored records. A proxy's local catalog never implies a complete upstream inventory. Eviction, capacity limits or a concurrent mutation withdraw completeness; readers fall back to database queries rather than returning false absence. In-flight fills are epoch guarded. Optional warm-up failures leave normal reads available.

Parsed metadata projections use a separate 64 MiB weighted Caffeine cache instead of a 128-entry LRU. Content/policy fingerprints retain unchanged projections across successful freshness checks. Parsed declared POMs remain shared by content hash. Compiled models and selected dependencies retain their shorter scope lifetime; shared structural records never bypass authorization.

Every public call validates the current repository policy. Within that call a proof reuses the validated scope rather than rebuilding it at each nested freshness check. Proofs cannot move between callers or persistence sessions across threads. A subsequent call still observes policy revocation, including edits that did not increment repository revision.

## Commit and cluster contract

Repository writer sessions collect exact coordinate notices and publish them only after a successful commit. A bulk mutation yields one deduplicated batch; the notification queue is bounded and coarsens overflow to whole-repository invalidation. Configuration notices cannot erase a preceding content notice. Local invalidation is immediate; multicast runs asynchronously, outside mutation and database locks. Delivery retries coarsen instead of accumulating unbounded work.

The committed repository journal is the recovery authority. Every replica checks its cursor at public boundaries and replays missed changes. Multicast order never advances this cursor. A journal reset or missing history causes a conservative clear. This handles replica outages and missed notifications; it does not make arbitrary direct SQL changes observable. External writers must maintain the journal or explicitly purge caches. Test fixtures that simulate reuploads must follow the same contract.

Internal notifications use the platform's internal service domain. Manual admin purges can target a repository and its delegates or all repositories, optionally across replicas. Parsed content documents are retained unless explicitly selected for purging. A manual purge drops local resolution-scope state. Still-valid authenticated scope tokens are reconstructed and refreshed on their next request, as on a newly joined replica. Payloads are never deleted by these actions.

## Metadata dominance

`StoredNature.dominanceFilter` and `RepositoryDelegate.dominanceFilter` are optional preferences independent of content constraints and role rules. Preferences combine along delegation paths. An eligible, authorized preferred repository is tried first. Only a nonempty, visible first-level version result suppresses later contributors. Missing or filtered results retain normal fallback. Without a preference the existing merge behavior remains unchanged. Group plugin and version-level snapshot metadata continue their normal merge behavior.

`KnownArtifactFilter` expresses positive local artifact knowledge and is valid only in a dominance expression. It must not be used as a content exclusion filter: absence from an incomplete local cache cannot establish ownership. A coordinate expression can instead explicitly declare a preferred namespace. No namespace is hardcoded and existing repository configuration is not silently changed.

The same selection governs proxy refresh, REST metadata projection and the backend MC resolver. Already cached fallback metadata cannot leak into a winning dominant projection. Nested composites, view constraints and repository permissions still apply.
