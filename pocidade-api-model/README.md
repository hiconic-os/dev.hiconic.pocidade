# Pocidade administration API

Domain: `pocidade`. Web RPC uses modeled entities and reasoned responses.
Requests carry standard Web API mappings as well:

| Method | Relative mapped path | Request |
| --- | --- | --- |
| GET | capabilities | GetPocidadeCapabilities |
| GET | repositories | ListRepositories (format, offset, limit; max 200) |
| GET | repository | GetRepository (name) |
| POST | repository | CreateRepository (repository) |
| PUT | repository | UpdateRepository (repository, including revision) |
| DELETE | repository | DeleteRepository (name, expectedRevision) |
| GET | repository/authentication | GetProxyAuthentication (name; status only) |
| PUT | repository/authentication | UpdateProxyAuthentication (name, expectedRevision, username, confidential password, remove) |
| GET | security | GetRepositorySecurity |
| PUT | security | UpdateRepositorySecurity (security, including revision) |

Actual prefix is the platform Web API prefix plus domain routing. Consult the
platform's generated API description for body/query parameter encoding; these
are modeled request mappings, not independently handwritten JSON endpoints.

All administration requests extend AuthorizedRequest through RepositoryAdminRequest,
with `@AllowRoles("repo-admin")`. The configured service model also allows the
platform-configured Reflex admin roles. Annotations are functional dependencies, not
model dependencies. Their runtime evaluation comes from the Auth RBAC module.
Capabilities are public and contain no repository contents. Content permissions
are distinct from administration permissions.

Repository names are stable and cannot be renamed by UpdateRepository. Concrete
kind and package format are immutable. NPM operations are not supported yet.
Updating requires the read revision. Deletion is non-cascading and refuses stored
content or virtual memberships. Composition cycle validation uses the same write
lock as other administration transactions. For multiple nodes, configure a shared
LockingContract rather than the local app's singleton implementation.

Reasons: standard NotFound/AlreadyExists/InvalidArgument plus RepositoryNotFound,
RepositoryRevisionConflict, RepositoryInUse, RepositoryCycle and InvalidRepositoryRule.
The web module assigns appropriate HTTP metadata; specialized NotFound remains 404.

`ResolutionRequest` reserves a separate family for future modeled resolution
operations. It deliberately specifies no premature graph/locking contract.

## Maven transport boundary

A dedicated servlet accepts `/maven/{repository}/{remainder}` and translate
GET/HEAD into reasoned repository-content operations. OPTIONS advertises capabilities;
write methods currently return 405. Path decoding,
artifact/part/metadata addressing, authentication and content policy enforcement
must happen before touching ResourceSource payloads. This is a separate protocol
adapter, not the administration Web API and not the future resolution API.

Unknown repository and missing part both use HTTP 404, with distinct modeled
Reasons; an optional stable error header can preserve this distinction for HEAD.
Upstream transport failures must not be turned into artifact misses. The Maven servlet is registered under /maven, outside the Web API prefix.

## Artifact maintenance contracts (modeled, executor pending)

ArtifactSelection contains repositoryName, full-match regex groupIdPattern and
artifactIdPattern, and versionRange (a semantic version expression, including an
exact version). Missing regex means unrestricted on that dimension. Execution
must require a nonempty version expression and a physical owning repository;
virtual lookup must not silently expand a destructive operation across stores.

PreviewArtifactDeletion -> ArtifactDeletionPlan lists the exact canonical GAVs,
part count, logical bytes and a confirmation token. DeleteArtifacts requires that
token and the same selection. The future executor must bind the token to the
selected records/content state and reject stale plans rather than expanding the
selection at deletion time. Physical payload cleanup is deferred and reference-
aware: logicalBytes is not promised freed disk space. Shared ResourceSources must
be retained while any StoredContent references them, including metadata. A final
reference check must be coordinated with new references before deleting bytes.

UpdateArtifactReleaseMarkers adds/removes marker strings on one exact Artifact.
Markers do not change version identity, payload bytes or embedded ArtifactReflection;
no version aliases are modeled. A marker alone is not a reference-count/pinning rule.

These three request contracts have Web API mappings but currently return the
standard UnsupportedOperation Reason from the administration processor. They
are not advertised as implemented deletion/payload-GC operations. Their execution
is the next content-lifecycle increment, after ownership and cleanup are settled.

## Artifact browsing

`SearchArtifacts` is one search request with a modeled `ArtifactSearchMode`:
`artifacts` returns grouped `ArtifactGroup` rows (groupId, artifactId, visible
matching versions); `versionedArtifacts` returns `ArtifactVersionInfo` rows
(groupId, artifactId, version, visible physical repository occurrences).
`ArtifactSearchPage` extends `Paginated` and contains one polymorphic rows list.

The request inherits `HasPagination` through `ArtifactBrowseRequest`: pageLimit
(default 50), pageOffset (default 0). An explicit pageLimit of 0 means unlimited,
as defined by pagination-model. Pagination and hasMore apply after authorization
and grouping in the selected mode, without exposing totals for hidden records.
Changing filters or mode starts from offset 0. Stable ordering uses groupId,
artifactId, the version string and physical repository name; it is not semantic
version ordering or a snapshot across concurrent repository changes.

The initial free-text semantics are case-insensitive whitespace-separated terms:
each term must occur in the groupId, artifactId or version of a visible record.
No regex or wildcard syntax is interpreted. Optional groupId, artifactId and
version fields add exact filters. repositoryName restricts the physical inventory
or expands virtual members, checking every repository on the membership path.
This is inventory search, not virtual dependency-resolution precedence.

`ListArtifactParts` takes a concrete ArtifactAddress and the same optional
repository scope. It returns paginated Part projections with classifier, type,
resolvedVersion, size and checksums, without ResourceSource locators.
All browsing evaluates the caller's effective roles with the ordered browse
rules on the server. A version with parts is visible only if a part is browseable.
For an artifact without parts, the coordinate-only browse decision applies.
Hidden and nonexistent scopes return empty results alike. Storage and policy
objects are never returned by these search projections.

Web API mappings: GET `artifacts/search` and GET `artifacts/parts`.
The UI requests pages of 25 rows and uses an intersection observer for infinite
scroll, with a keyboard-accessible Load more fallback. Routes encode search
options and filters. A result click opens/focuses a derived workspace tab; changing
the result mode changes the current search tab. Inactive tabs keep loaded rows
and scroll position. Ctrl/Cmd-click uses the ordinary browser link behavior.

The initial search scans sorted database candidates in batches and loads their
parts in batches. Free-text matching and policy filtering happen in Java; this
is not yet a database full-text index. Large-repository performance and indexing
are a later optimization, without changing the modeled pagination contract.

## Part actions

Part projections include createdAt (repository ingest time), an opaque revision
and server-computed canDownload/canDelete flags. These actions are checked again
against the caller's effective roles, including the selected repository scope.

DownloadArtifactPart (GET artifacts/part) returns a transient Resource payload
with a Maven filename. The Web API mapping streams it as a download; Web RPC
transfers its binary data to the UI without exposing the storage locator.
DeleteArtifactPart (DELETE artifacts/part) requires the part address and the
expected revision from the listing. A changed part returns PartRevisionConflict
(HTTP 409). The operation uses the same mutation lock as repository management.

Deleting removes only the logical Part using DeleteMode.ignoreReferences. The
current repository model has no persistent incoming references to Part. Sources
and payloads may be shared and are retained: this operation does not reclaim
BLOB space or run reverse-reference discovery. Managed source usage tracking and
physical cleanup remain separate work. The API response reports payloadRetained.


`ListRepositoryPath` (`GET /api/v1/pocidade/inventory`) resolves a repository-relative
logical Maven path. Directory results contain only immediate, authorized children,
with polymorphic `InventoryFolder` and `InventoryPart` entries and pagination-model
`hasMore`. File results contain an exact `ArtifactPartAddress` for download through
the same API; source locators are never exposed. The Maven GET/HEAD adapter under
`/maven/<repository>/...` evaluates these requests with caller authentication and
negotiates HTML or registry-backed modeled representations. HTTP 406 uses an
InvalidArgument Reason and a JSON fallback; other InvalidArgument failures remain 400.


Repository updates now accept StoredRepository.contentFilter and ordered virtual
RepositoryDelegate entries. InvalidArtifactFilter reports invalid patterns/ranges or
trees. RepositoryContentConflict rejects a store constraint excluding existing data.
Legacy member-only input is migrated to delegates on save; mixing both forms is rejected.

DownloadRepositoryFile maps GET file with repositoryName/path/fetch/file/expectedRevision
and returns an authorized Resource payload. It resolves generated metadata and checksum
sidecars as well as ordinary files. InventoryPart.generated identifies generated
representations; its revision, size and checksums match the logical download. Generated
metadata has no physical upload timestamp. InvalidRepositoryMetadata is a server-side
Reason (500), distinct from caller InvalidArgument (400) and ProxyFetchFailed (502).


BrowseArtifactArchive (GET artifacts/archive/path) projects immediate archive folders,
entry information and a bounded preview as ArchivePathInventory. Repository download
permissions and expectedRevision checks apply. MavenEndpoint adds archive/archiveDownload
actions and archivePath; the servlet maps these to BrowseArtifactArchive and
DownloadArchiveEntry rather than interpreting ZIP payloads itself.

Proxy authentication updates are independent transactions with the repository revision
as concurrency fence. Null password preserves an existing password; initial setup
requires a value. Explicit remove=true requires absent username/password and clears
owned credentials plus any legacy external profile reference. Responses contain no
secret, only username, passwordConfigured, externalProfile and repositoryRevision.
The request password is @Confidential; ordinary repository updates never carry it.

## Graph resolution

`ResolveArtifacts` (`POST resolve`, service domain `pocidade`) accepts `repositoryName`,
`terminals` (`groupId:artifactId#version` or `#versionRange`), `mode` (`classpath` or
`transitive`) and `scope` (`compile`, `runtime`, `test`, classpath mode only).
Transitive mode also supports `respectExclusions`, `includeParents` and `includeImports`.
A terminal is a dependency, not a workspace project: normal Maven scope propagation
applies to its downstream dependencies.

The response `ArtifactResolutionResult` contains the existing mc
`AnalysisArtifactResolution`, elapsed server time and effective request settings
without authorization/session credentials. Partial graph failures remain typed mc
Reasons, including forbidden POM/metadata access. Invalid inputs and unavailable
repositories are unsatisfied requests. Resources and POM Part objects are omitted
from the response. The graph retains shared references and should be transferred
through model-aware marshalling, not recursively expanded as a JSON tree.

The API accepts the caller's ordinary authorization; resolution does not grant any
additional content privilege. Every POM/metadata access uses the selected logical
repository's normal policies, proxy behavior and ordered virtual delegation.

### Transient view compilation

`InspectRepositoryView` resolves configured view dependencies and returns a detached
`RepositoryViewInspection` extending `CompiledRepositoryView`. The result includes typed
mc filter constraints, definition/descriptor/dependency/lock references, fingerprint and
compilation time. `CompileRepositoryView` (`POST repositories/view/compile`) reuses a supplied
successful `AnalysisArtifactResolution` for that configured view; its terminals must match.
It loads authorized view definitions and returns a transient compilation for inspection.
Supplied analyses never replace an active repository overlay or populate its trusted cache.
Both operations use `RepositoryAdminRequest` and the existing role authorization.

These values live in the API model only; no projection/reference/filter tables are maintained.
A disposable persistent compiler cache may serialize a result after fresh input verification;
it does not turn these API values into persistent entities.
Fresh analysis and compiler reuse are separate: unchanged selected inputs reuse the in-memory
compiled result. `evaluatedAt` records compilation time, not every later freshness check.
Scope tokens can be reconstructed by replicas sharing the same repository journal/database;
the original expiry and effective generation must still match after refresh.


## Retention policy and preview API

Repository-admin requests now include ListCleanupPolicies, SaveCleanupPolicy, DeleteCleanupPolicy, PreviewCleanup, GetCleanupPreview, ListCleanupPreviews and ListCleanupPreviewEntries. Web API mappings are cleanup/policies (GET/POST), cleanup/policies/delete (POST), cleanup/preview (POST to create, GET to inspect), cleanup/previews (GET history) and cleanup/entries (GET paginated rows), beneath the normal Pocidade API root. Policy changes use an expected revision; deletion of a policy retains its preview history.

CleanupPreview contains the policy snapshot, target identity/fingerprint, counts, source evidence and failures. CleanupPreviewEntry carries exact GAV, decision, upload date, referenced bytes and typed Reasons. Collection endpoints use pagination-model hasMore; limits are 1..200. Entry filters and sorting operate on the immutable recorded result. Repository management is checked in addition to request role metadata; snapshots and history are bound to the effective role context that created them. No artifact/content deletion or scheduled execution request is introduced.


## Selection rule administration

ListSelectionRules, GetSelectionRule, SaveSelectionRule, DeleteSelectionRule, ValidateSelectionRule and PreviewSelectionRule expose rules, rules/get, rules/delete, rules/validate and rules/preview under the normal Pocidade API root. All use RepositoryAdminRequest authorization. Save and Validate accept either DSL source or a typed operational expression; Save binds references and uses expectedRevision. Rule details expose formatted source, the typed expression, direct referenced metadata and direct dependent rules.

Expressions and their enums are imported from the independent pocidade-rule-model. RuleDocument is the versioned transport/storage envelope, not a mapped entity. Repository rule scope and evaluation repository are distinct: global rules are reusable across evaluation repositories, while local references remain bounded to their owner's scope. Preview returns paged ArtifactCoordinates for the currently known visible inventory and is not an upstream import plan.


### Repository routing configuration

NativeNature exposes no content constraint, dominance filter or external change source. ProxyNature and RemoteNature use UpstreamNature.artifactFilter (RuleArtifactFilter) for responsibility; this does not constrain publication. On save, the server validates and expands coordinate-only rule references and ignores caller-supplied expandedSource. ValidateSelectionRule.artifactFilter selects the same validation profile for inline editor diagnostics. Pocidade upstream access automatically supplies its cursor change API. RepositoryDelegate.exclusive defaults to true and selects the whole artifact offer, including metadata, exact-version files and part reflection. Nonexclusive delegates explicitly merge. Delegate array order is saved verbatim; insertion suggestions belong to the UI. Views only project the configured base and never import repository configurations.
