# Repository views and retention foundations

Repository composition and view application are separate relationships. Both now live on the stable Repository identity: `CompositeNature` owns delegate configuration, `ViewNature` owns base/view configuration. Historical CompositeRepository/VirtualRepository/ViewRepository identity types remain migration contracts. Every combination can nest; cycles are rejected on save and detected at runtime. Endpoints remain top-level `/maven/<name>/...`. See [repository-natures.md](repository-natures.md) for the data transition.

## Definition resolution

A view dependency resolves against the base graph with its content, delegate and view filters disabled. This bypass is an internal explicit traversal mode, not a public API/endpoint switch. Global/repository security rules still apply along every path. POMs, parents/imports and view dependencies are resolved with mc. Terminals and actual view dependencies must have a valid `repositoryview.yaml` part. Auxiliary descriptor artifacts need not be views.

The server and existing mc repository-view resolver share `BasicRepositoryViewResolver.composeRepositoryViews`. This composes repository declarations, filters, selectors and enrichments; the server retains only the resulting filters. Remote locations or credentials in a view cannot introduce new server backing repositories. `repositoryMappings` binds a declared mc repository name to a node of the base graph; identical names bind automatically. Unknown bindings fail rather than opening an unrestricted fallback.

The artifact's structured `Release` metadata is the release marker, not its name. A release definition may depend directly only on exact release views. A ViewRepository may demand release roots (then exact roots and release definitions throughout) or development roots, or accept either. The application-mode flag `developmentMode` is separate: it uses the existing mc StandardDevelopmentViewArtifactFilter semantics to open groups outside the restriction's responsibility. Inner views still constrain outer views; development mode cannot reopen an inner exclusion.

## Shared overlay

View constraints enter the same branch filter stack as stored/delegate filters. Thus search, inventories, HTML and modeled directory browsing, direct artifact/part access, generated metadata, Prepare, Bulk and remote resolution all use the same view. No special view filtering is added to the remote transitive walker. An explicit URL cannot bypass a metadata restriction.

Metadata contributors are selected with partial coordinates; concrete versions are filtered afterward. Existing metadata projection recalculates latest/release/snapshot information and sidecar checksums for the effective view. Definition resolution can also synthesize native metadata from stored records, even when no metadata file was uploaded.

## Refresh

Each explicit OpenResolutionScope forces view-dependency resolution before the scope is established, including non-transitive scopes. Manual inspection can force it too. Unscoped requests reuse a successful evaluation for `refreshSeconds` (default 60). This is a fixed window from successful completion; reads do not extend it. Concurrent overdue refreshes coalesce, as do force requests already waiting on the same evaluation.

Resolved artifact identities, POM/definition revisions, composed filters and base configuration determine a generation. Unchanged reevaluation preserves the generation. Changed generations enter metadata/cache and cursor/scope fingerprints; old scopes return FreshnessScopeExpired and old cursors RepositoryCursorInvalid. The native mc checkpoint then rebases metadata using its existing invalidation path. Captured payload bytes remain immutable. The native mc expert also opens and carries a scope for single-part inventory/download without doing a transitive prefill.

Scopes retain their immutable-by-ownership compiled values in replica-local memory until expiration. If a newly compiled generation or repository/security configuration differs, the scope fails explicitly instead of silently mixing generations. Unscoped classic resolvers use the bounded freshness window. Successful reads do not extend that window.

## Transient compilation and inspection

There is no persistent ViewProjection. CompiledRepositoryView, ViewConstraint, ViewReference and ResolvedViewFilter belong to the API model only; they have no data-access tables. A compilation contains typed mc filters and inspection references:

- concrete definition artifacts and their physical source repository;
- resolved view dependency edges, requested version expressions and issuing view;
- descriptor artifacts needed to reconstruct the definition;
- explicit locks with their issuing view, quality and candidate physical owners.

Lock references conservatively protect all copies within the base graph; cleanup can narrow ownership using bindings later. Non-lock filters may describe further matching versions: absence from the explicit lock rows is not proof that an artifact is unprotected.

InspectRepositoryView returns a detached copy of the in-memory compilation, including constraints and references. CompileRepositoryView accepts an existing successful dependency analysis with terminals matching the configured view dependencies. It reads authorized definition parts and composes a transient result for the caller; supplied analyses never replace an active repository overlay or enter its compiler cache. GetRepositoryUsage finds the transitive reverse closure across composition and view-base edges. This supplies the roots that a later cleanup of a native repository must consider. CompleteViewDependencies suggests known authorized artifacts with the view part; free coordinates remain accepted and are validated on save. The admin UI exposes base, dependencies, quality, mappings, development mode, refresh, reference inspection and dependent repository discovery.

Deletion is deliberately not implemented here. Cleanup must be coordinated with knowledge of the whole graph, while its physical deletion target is native. It must refresh required dynamic views, account for selected historical/unmounted view artifacts as its policy specifies, protect their dependencies, and refuse to conclude “unreferenced” from failed/incomplete view resolution. Current inspections cover configured endpoints and their transitive definitions; they are not an inventory of every historical view artifact. These references must be recomputed for a cleanup decision, not queried as a permanently current structural mirror. A future cleanup policy must select/discover those additional roots explicitly. Policies for latest-per-major/minor, age, scheduling, preview/execute and resource reference handling remain the next stage.

## Compiler cache after fresh analysis

The legacy mc filesystem implementation first resolves dependencies, then hashes the base
configuration and solution coordinates and loads `<view>-effective-<hash>.yaml` when present.
Pocidade uses the same separation of freshness and compilation, with a bounded in-memory cache and a shared persistent compiler cache:

1. Refresh and resolve the definition dependencies when a scope/refresh requires it.
2. Inspect selected definition-part availability, origin and revision; include actual POM
   descriptor revisions, normalized solution/terminal identities, base graph and security,
   mappings, quality, development mode and compiler-format version in an ordered SHA-256 key.
3. Reuse an in-memory compilation on an unchanged key. On a memory miss, load the shared
   persistent compiler artifact. Both paths skip definition YAML decoding and view composition.
   Changed inputs are compiled again. Metadata revisions alone do not force compilation when
   the selected immutable inputs remain unchanged.
4. Cache compiled predicates weakly by the immutable derived filters, avoiding repeated expert
   construction for each path query. API inspection returns detached models.

The in-memory compilation caches are bounded to approximately 1024 entries; scopes may retain
values until expiry. The persistent cache uses one `ViewCompilationCacheEntry` per input key:
compiler format, repository name, an opaque CLOB payload, SHA-256 and creation time. The envelope
binds format and input key into the checksummed payload. It serializes the transient compiled
model; it introduces no persistent constraint/reference entities or relations.

The compiled cache is disposable derived data. Dependency analysis and authorized inventory
probes always precede reuse. Missing, incompatible, malformed, misbound or corrupt entries are
misses and are replaced by a fresh compilation. Cache-access/write failures are logged and do not
turn a successful compilation into a failed view request. Each payload is bounded to16 MiB.
Compiler format changes change the input key. `evaluatedAt` remains the original compilation
time, not the time of a later freshness check or deserialization.

Compilation and serialization happen outside the shared mutation lock. The final indexed
lookup/upsert is one short transaction under the existing DB-backed cluster mutation lock;
the input key is unique. Parallel replicas may compile the same input independently and upsert
one cache record. Validation of unsaved configurations and caller-supplied analyses do not
populate this shared trusted cache. Entries do not reference Repository entities and are not
correctness-critical: they may be deleted at any time. Creation time is indexed for subsequent
cache maintenance; automatic retention/scheduling is not part of this stage.

## Replica-independent scopes

Scope tokens are versioned AES-GCM-authenticated claims using the shared repository journal's
secret/epoch, with fixed expiry, repository/policy/role binding and effective view generation.
They authorize no content; each normal repository read still performs its access checks.

A replica seeing an unknown valid token validates the policy binding before refreshing. It
refreshes source feeds for a transitive scope, resolves/compiles its views, and compares the
result with the token's generation binding. On equality it admits the original token with its
original expiry and retains local single-flight/file-freshness state. On disagreement it returns
FreshnessScopeExpired; the caller must open a fresh scope. Concurrent first requests on the same
replica coalesce. There is no load-balancer affinity requirement. Replicas share the repository
DB/journal and content storage, including the shared compiler cache; live compiled values and per-file coalescing remain local;
therefore one additional refresh per participating replica is intentional.

Old unregistered UUID scopes expire through the existing FreshnessScopeExpired path during an
upgrade. Former derived-view tables in an existing DB are no longer mapped or read; no destructive
schema cleanup is performed by this change.

## Local fixtures

`pocidade-local-app/demo/SeedViews.java` is an opt-in offline importer, analogous to SeedDemo. It adds two view artifacts under `dev.hiconic.demo.views` in demo-open, plus demo-open-composite, demo-open-release and demo-open-development. Existing entries are retained. It journals newly inserted artifact identities and uses the configured ResourceStorage. Never run it while the normal app holds the same H2 database.

## Verified implementation

84 Java integration tests, 18 focused mc tests, and 48 browser tests pass. Actual HTTP checks cover both demo views, a blocked direct address, development-mode access outside the locked group, and the scope endpoint property. A normal mc Wire/classpath walk against demo-open-release succeeds with an intentionally invalid Maven fallback URL; native parallel Bulk and direct Web-RPC captures also pass. The local app runs with the existing H2 database and the demo endpoints seeded. Artifact publishing/cleanup remains outside this change. Timestamped SNAPSHOT view-artifact part addressing has not been validated by these fixtures.


## Cleanup preview implemented (2026-11-22)

The named-policy read-only planner described above is now implemented. Automatic reverse-graph view endpoints can be selected by quality, explicitly selected endpoints are additive, and historical/unmounted view artifacts can be supplied through additional typed roots. All roots resolve freshly; effective filters and definition/descriptor/viewDependency/lock references protect physical copies conservatively. No permanently current structural mirror is introduced. Failed roots, missing upload timestamps when age protection is requested, or detected changes during planning leave otherwise unprotected versions undetermined.

Newest-per-major/minor selection considers published versions outside the candidate version range too. Parts are loaded only for selected coordinates in bounded query batches. Literal/prefix regular expressions can narrow indexed group/artifact queries; arbitrary regexes and version ranges retain Java semantics. Each preview is currently bounded to 10,000 selected versions and 256 roots and is persisted as an immutable, role-bound snapshot with paginated inspection. Revalidation, distributed background execution, deletion and schedules remain future work. Referenced bytes deliberately do not claim to predict freed space because content can be shared.

The UI follows a bounded workspace layout: policy navigation/editor with fixed actions, result table and detail splitter, independently scrolling panes, resizable columns, linked coordinates and one workspace tab per preview. F1 and contextual help cover the rule, protection source and result sections in all eight languages.

Further agreed direction, **not implemented in this change**: keep one general artifact search and add classification filters such as repository views and models. Recognition should be based on known descriptor parts, not name heuristics; artifacts may have multiple traits, and a proxy only knows fetched/reflected content. A repository-view artifact result should offer a prefilled, validated ViewNature creation dialog, with an explicit base/mappings and exact-version versus development-range choice. It can also serve directly as a cleanup protection root without creating an endpoint.
