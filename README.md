# Pocidade

A Reflex-based package repository with a modeled Maven API and admin web application.
Maven reads/publishing, proxy caching, composite/release/development views, remote
resolution and native MC prefill/bulk downloads are implemented. Durable operations
cover synchronization, verified takeover, reviewed dependency imports and deletion.
Named retention policies can protect scheduled local cleanup. NPM remains a placeholder.

[Current Maven workflow status and closure checks](design-sketch/maven-functional-completion.md).
Historical dated design notes record earlier stages; the current status takes precedence.

## Artifacts

| Artifact | Responsibility |
| --- | --- |
| parent | Group dependency ranges and Java 25 |
| pocidade-data-model | Repository/content data, ordered access rules, ResourceSource payloads |
| pocidade-reason-model | Structured repository-specific Reasons |
| pocidade-rule-model | Independent operational selection expressions; no persistence-model dependency |
| pocidade-api-model | Reasoned administration API, Web API mappings and RBAC annotations |
| pocidade-configuration-model | Access, database and resource-storage references |
| pocidade-rx-module | IncrementalAccess-backed administration and policy evaluation |
| pocidade-rx-module-test | H2 integration and ordered-policy tests |
| pocidade-webapp | Solid/hiconic.js administration UI; Maven and future NPM sections |
| pocidade-web-rx-module | UI integration, runtime configuration and HTTP Reason metadata |
| pocidade-local-app | Local H2/JDBC-BLOB-storage app with Explorer |

Repository coordinates are `dev.hiconic.pocidade:*#1.0.1` (local hc installs use
`1.0.1-rc`). Sources are published as `hiconic-os/dev.hiconic.pocidade`; standard
PR, explicit-range, unpublished and periodic workflows use the shared Hiconic CI.

## Build and run

Install the artifacts in the table's dependency order (tests are not installed):

```sh
cd parent && hc install
cd ../pocidade-reason-model && hc install
cd ../pocidade-data-model && hc install
cd ../pocidade-rule-model && hc install
cd ../pocidade-api-model && hc install
cd ../pocidade-configuration-model && hc install
cd ../pocidade-rx-module && hc install
cd ../pocidade-webapp && hc install
cd ../pocidade-web-rx-module && hc install
cd ../pocidade-local-app && hc install
cd dist/application
./bin/run
```

The UI uses generated local NPM model packages (`file:../.../dist/npm`), so build
models before `npm ci`. There are no checked-in generated model packages.

Default UI: http://127.0.0.1:8097/pocidade/
Use the platform navigation for Explorer. See [local app configuration](pocidade-local-app/README.md).

Tests:

```sh
cd pocidade-rx-module-test
hc compile
hc test
cd ../pocidade-webapp
npm run build
npm test
```

Playwright can use an installed browser via `BROWSER_EXECUTABLE=/path/to/browser`.
UI component tests use modeled mock responses; H2 tests cover the actual storage
integration. They are distinct from live authenticated browser integration.

## Boundaries

The `pocidade` service domain is separate from Maven's path-oriented protocol.
Administration uses typed requests with `@AllowRoles("repo-admin")`; RBAC is
connected through the published RbacModelSymbols configured-model contract.
A public capability request reports session/administration availability without
exposing repository data. Web RPC and Web API share the same service contracts.

Content authorization is a separate ordered rule system: global rules followed
by repository rules; last full-match rule wins, otherwise access is denied.
Multiple roles and actions form a cross product. These policies are modeled and
unit-tested and enforced by the Maven read API for streaming, metadata and listings.
Publishing, deletion and bulk operations use the same policy system. Content permissions
do not authorize users to change policy itself; future NPM operations must preserve this separation. The data access uses role-based Hidden metadata and a model-security aspect; it is visible to repo-admin and configured Reflex admin roles.

[Data-model design](pocidade-data-model/README.md) and [API mappings](pocidade-api-model/README.md).

License: Apache-2.0.

The admin UI now has a shared Maven/NPM workspace with independent search tabs,
repository-management tabs, toast notifications and an on-demand activity log.
Artifact search supports grouped/versioned tables, server-side browse policy
checks and pagination-model driven infinite scroll. NPM tabs remain placeholders.


Artifact inspection supports selecting grouped search rows for an inline panel, or
opening the unversioned artifact overview in its own tab. Both share the same
artifact details component. Artifact-level metadata appears there; snapshot metadata
and literal files appear in version detail. Both tables keep classifier/type columns;
literal stems are italic and exact filenames appear in the inspector. Lucide icons
identify content, independently of the addressing scheme. Text previews are bounded
to 64 KiB by default (API maximum 256 KiB), XML is highlighted with escaped markup,
and downloads return the exact stored bytes. Server-side ordering applies before
pagination; version ordering is textual, not Maven semantic version comparison.

Content API requests now use optional authentication. Public access requires an
explicit `everyone` policy audience for the relevant actions; it does not expose the
administration API or the underlying access. The Maven servlet delegates to
this API with the caller's context. The demo metadata files are inspection fixtures;
native and proxy metadata uploads are reconciled with local/upstream contributions.
All repository natures use the shared metadata projection described below.


## Local HTTP endpoints

The local app sets `defaultEndpointsBasePath: ""` and `endpointPath: api/v1`:

| Purpose | Path |
| --- | --- |
| Web application | `/pocidade/` |
| Web-RPC used by the application | `/rpc` |
| Modeled REST API | `/api/v1/pocidade/` |
| REST inventory | `/api/v1/pocidade/inventory?repositoryName=demo-open&path=dev/hiconic/` |
| Swagger / API Explorer | `/openapi/ui/services/pocidade` |
| Maven repository root | `/maven/<repository>/` |

The `/services` prefix is not used in this local configuration. API v1 denotes a
compatible service contract, not an application release; Maven URLs have no API
version. `ListRepositoryPath` is an optionally authenticated API request. It returns
`RepositoryInventory` containing typed `InventoryFolder` or `InventoryPart` entries,
or a resolved file. Folder lists contain only immediate children. Inventory is a
coordinate projection, not persisted folder entities. Group prefixes use indexed,
batched GM queries. Virtual members retain their declared precedence and access checks.
The servlet performs no persistence queries and evaluates the API as its caller.

Directories negotiate `Accept` against HTML and the platform marshaller registry,
including `application/json`, `application/yaml` and `text/yaml`. Quality weights,
media-range specificity, exclusions (`q=0`) and header order apply. Unsupported
representations return HTTP 406 with an `InvalidArgument` Reason serialized as JSON,
even when JSON itself was not accepted, so the failure remains machine-readable.
Responses vary by Accept and credentials. Directory listings and errors remain
non-cacheable; stored-file caching follows the policy below.
GET and HEAD support conditional/ranged reads; PUT publishes through the common API.
OPTIONS advertises supported methods. Other write methods return 405 with an UnsupportedOperation Reason. Directory URLs without a slash redirect to their canonical slash URL.
`pageOffset` and `pageLimit` control listing pages (default 200, maximum 1000).

```sh
curl -H 'Accept: application/json' http://127.0.0.1:8097/maven/demo-open/dev/hiconic/
curl -H 'Accept: application/yaml' http://127.0.0.1:8097/maven/demo-open/dev/hiconic/
```

To make a repository public: edit its access rules, add an allow rule with
**Everyone, including anonymous callers**, and select `browse` and `download`.
No role names are required for that explicit audience. Keep `publish`, `delete` and
`manage` role-bound. Global rules run first and repository rules follow; the last
matching rule wins. An optional content selector can expose just a coordinate subset.
Virtual access requires permission along the complete selected member path.
`demo-open` demonstrates public read-only access; the existing demo rules are retained.

Search inspection and file preview use bounded master/detail panes with independent
scrolling. A splitter supports dragging, arrow keys, Home and End; ratios are saved
locally. Opening a result link does not select its row or change the original search's
scroll position. Demo POMs are stored as indented XML; the importer upgrades only known
unchanged flat fixtures and updates their byte counts and checksums.


### Download integrity and caching

Maven GET and HEAD responses emit all valid stored `X-Checksum-Sha256`,
`X-Checksum-Sha512`, `X-Checksum-Sha1` and `X-Checksum-Md5` values that exist for the
file. No additional digest pass or payload read is needed for HEAD. These headers
match mc-core's checksum-header lookup, avoiding checksum-sidecar round trips.
ETag uses a stored digest (prefer SHA-256); Last-Modified uses the ingest timestamp.

The API projects anonymous download eligibility and immutable-release status:

- Published, versioned release files: `max-age=31536000, immutable`.
- SNAPSHOTs, staging content, unversioned files and Maven metadata:
  `max-age=0, must-revalidate`.
- `public` is used only when anonymous download policy permits it; otherwise `private`.
- `no-transform` protects the stored byte representation. Vary retains authorization
  and cookie separation. Directory and error responses use `private, no-store`.

Conditional GET/HEAD supports If-None-Match (including weak comparisons and `*`)
and If-Modified-Since. Authorization is evaluated before a 304; If-None-Match takes
precedence over the date validator. Invalid date validators are ignored. A stale
inventory revision is rejected with PartRevisionConflict/409 before streaming rather
than combining old checksum headers with new payload bytes. Failure responses clear
file validators/checksum headers and are never immutable-cacheable.

Run `node demo/CheckHttpHeaders.mjs` from pocidade-local-app to verify these behaviors
against the seeded local demo. The script uses only the explicit local cortex fixture.

### Endpoint help, proxies and archive inspection

`/maven/?action=help` documents endpoint parameters and HTTP methods. Add
`&accept=application/json` or `application/yaml` for modeled help. GET browses or
downloads, HEAD returns corresponding headers without bytes, OPTIONS advertises
methods, including PUT publishing; POST/DELETE/PATCH/TRACE return405 with a Reason. Query `accept`
overrides the header; `endpoint.accept` also works. Other controls are `pageOffset`,
`pageLimit`, `timeZone` (default UTC), `fetch` and `file`. HTML uses readable dates,
file icons and natural part order, with POM first.

Proxy repositories fetch missing files individually, including Maven metadata,
through the authorized API and persist their bytes/checksums in configured storage.
Search finds only copied artifacts, not versions merely mentioned in metadata.
Fetched non-metadata parts remain immutable in the cache. Metadata conditionally
revalidates after `proxyMutableTtlSeconds` (default 60) for requests without a
resolution scope. The window starts at the last successful validation, is shared
through the database and never slides on reads. New scopes bypass this window;
transitive scopes refresh their change feeds and reuse unchanged validated metadata.
Known change-feed invalidations and explicit refresh requests override the window;
zero disables it. Confirmed missing metadata is also remembered in a bounded
per-replica cache for the window; new scopes, explicit refresh and known change-feed
invalidations bypass remembered absence. `fetch=false` uses only local data; `file=true`
explicitly requests an otherwise ambiguous extensionless file. Concurrent requests
for the same file share a fetch. Transitive import remains a later step.

Proxy credentials are managed dynamically under **Upstream authentication** in the
repository editor. A confidential dialog sets a Basic-auth username and password
(or token as password); changes save immediately, separately from the repository
form. Empty password on update keeps the stored value; removal is explicit.
`GetProxyAuthentication` returns only username, configured status and repository
revision. `UpdateProxyAuthentication` requires that revision and never returns a
password. Request/persisted password properties carry `@Confidential`. Owned
`ProxyAuthentication` records are not reachable from repository response graphs
and are removed when their repository is deleted. Secrets use the configured
database's storage protection; `@Confidential` is metadata, not encryption at rest.

Legacy `credentialReference` profiles in `PocidadeConfiguration.proxyCredentials`
remain supported (including bearer tokens). Dynamic setup replaces the reference;
removal clears both the owned credentials and reference. Authorization is stripped
on cross-origin redirects. Upstream failures produce sanitized Reasons.

JAR/ZIP/WAR/EAR detail panes offer expandable archive trees, text entry previews and
entry downloads. Checksums stay in details, without a redundant table action.
Inspection never extracts files; unsafe paths are omitted. Configurable defaults:
64 MiB archive, 32 MiB entry download, 5000 listed entries.

HTML listings use semantic breadcrumbs (`root / groupId:artifactId#version`)
when visible coordinates identify a directory unambiguously. The API exposes this as
optional `RepositoryInventory.location`; conflicting interpretations fall back to the
raw path. Only browse-visible data contributes. Breadcrumbs, Help and pagination use
buttons, leaving canonical query-free listing links as the only hrefs for Maven
HTML scanners. Run `node demo/CheckListingBrowser.mjs` in pocidade-local-app for the
browser navigation/compatibility check (requires the webapp's installed dependencies).

Every dot-separated group segment is individually navigable to its group prefix.
Coordinate delimiters use a muted color; `:` and `#` have small CSS margins.
Copied coordinate text contains no added spaces.

HTML part listings show the full SHA-256 digest with click-to-copy. Clipboard failure exposes the full value for manual selection. The
column is omitted for folder-only pages; all available checksum algorithms remain
in the modeled inventory and download headers. No payload read is needed to render it.
The filename column fits its longest filename; when space is tight, the checksum
shrinks and is visually ellipsized using CSS. Row text shares one baseline. Its full value remains available on hover and click-to-copy.

Virtual repositories combine directory entries and resolve ordinary conflicting
files by ordered, eligible delegation paths. Maven metadata is projected from all
accessible contributions and known published native/cached artifact records.


### Repository content filters and delegates

StoredRepository.contentFilter is a repository-wide content constraint.
VirtualRepository.delegates is an ordered list of RepositoryDelegate objects
(repository + optional filter). A delegate can reference another virtual repository;
filters intersect along each path. Multiple paths to the same physical repository
stay distinct for eligibility and precedence. Permissions are evaluated separately
and remain required. Disabling role security does not disable content constraints.

ArtifactFilter is autonomous to Pocidade. CoordinateArtifactFilter supports full Java
regexes for groupId/artifactId/classifier/type and a VersionExpression versionRange.
ArtifactFilterGroup composes all/any/not (AND/OR/NOT); NOT has exactly one operand.
Null filter/field means unrestricted; an enabled empty classifier matches the main
part. Trees are bounded and validated, including regexes, ranges and cycles.
Missing coordinates are unknown: metadata candidate selection does not reject an
artifact merely because its versions are not yet known. Actual metadata entries are
filtered once those coordinates are available.

Administration copies filter trees into owned persistent entities. Narrowing a store
constraint checks existing artifacts/parts first and returns RepositoryContentConflict
without committing if they would be excluded. Proxies skip ineligible requests before
network access and check the current policy again before committing fetched content.
Native and proxy publishing enforce the same content contract and publish permission
before opening the upload stream and again before committing. Legacy members lists are readable during migration; saving
a virtual repository writes delegates and clears the legacy list.

The admin UI uses structured fields and AND/OR/NOT groups, with readable summaries
and move-up/down controls for delegates. No separate filter DSL/parser is required.

### Generated Maven metadata

All Maven repositories, including unfiltered physical stores, serve logical metadata through the central
API. Every eligible proxy is queried/revalidated for an exact metadata request;
finding native metadata does not stop aggregation. Folder/search discovery remains
local-only. The projection combines version lists using semantic version ordering,
removes duplicates and derives latest/release. Known published artifact records also
contribute even if no native metadata file exists. Plugin-prefix conflicts and snapshot
classifier/extension conflicts use eligible delegate order. Legacy snapshot timestamp/
build-number fields stay together from the first contribution providing that tuple;
modern snapshotVersion records retain their source values, rather than fabricating
new timestamp/value combinations.

The generated representation never overwrites upstream metadata in storage. SHA-256,
SHA-512, SHA-1 and MD5 headers and checksum sidecars describe the generated bytes.
Upstream signatures are not reused for generated metadata (404). Logical downloads
use DownloadRepositoryFile (/api/v1/pocidade/file), with an optional expectedRevision;
part previews/downloads and part-list checksums use the same filtered projection.
Generated metadata uses private revalidating caching and content-derived ETags, with
no Last-Modified because source timestamps do not track filter/config changes.
Upstream failures abort aggregation rather than silently returning a partial result;
invalid stored metadata produces InvalidRepositoryMetadata with repository/path context.
Projection input/output is bounded to 16 MiB and entries to 100000.


### Repository change-source definitions

StoredRepository.changeSource is optional (none). ArtifactIndexChangeSource and
PocidadeApiChangeSource are distinct provider definitions; additional vendor APIs can
be modeled separately. The definition carries freshnessSeconds and completeInventory.
Changes-only knowledge does not authorize excluding unlisted artifacts. These are
persisted, validated configuration contracts and UI fields used by the feed adapters
and resolution-scope refresh. Pocidade exposes its own cursor API rather than requiring
a synthetic legacy artifact-index. Native local knowledge needs no external change source.

Refresh triggers are an expired freshness window, a new explicit resolution
scope and remote-transitive resolution start. Exact release dependencies avoid metadata;
a source-state snapshot should be reused for an entire modeled resolution. For plain
HTTP clients a bounded freshness window is acceptable; immediate post-publication
visibility requires an explicit refresh/source-revision requirement.

Important legacy compatibility finding: the checked-out mc RepositoryConfigurationProbing
ANDs an explicit artifactFilter with its derived group filter. AllMatchingArtifactFilter
therefore does not, in this implementation, turn a partial artifact-index into a safe
unrestricted repository. The IDE-bundled version still needs verification. Two client
aliases of one broad virtual URL (tracked entry first, untracked unrestricted fallback)
are a possible configuration bridge, not yet tested against that client. Never advertise
known cached content as an exhaustive legacy inventory without the corresponding contract.

### HTTP archive browsing

Filename links remain canonical Maven downloads. A separate Browse button on archive
rows opens `?action=archive`; `archivePath` selects an archive directory or entry without
changing the Maven URL path. HTML provides directory navigation, bounded text previews
and entry downloads. JSON/YAML marshal ArchivePathInventory. `action=archiveDownload`
returns the selected entry as an attachment. All operations delegate to the same authorized
archive API as the administration UI. Archive responses are private/no-store and never
reuse the original archive's checksum headers for an entry. Run
`node demo/CheckArchiveHttp.mjs` in pocidade-local-app for live browser/HTTP verification.

Artifact-index discovery defaults to the artifact coordinates meta:artifact-index#[1,)
and its gz part. Existing publication advances the index artifact version; a fixed
version-1 path would not observe later indices. indexPath is only an optional fixed-file
override. The client configuration and feed contract determine whether the index is
changes-only or also an exhaustive availability filter.

## Maven resolver

The left navigation includes **Resolve Maven dependencies**, opening an independent
workspace tab. Choose a native, proxy or virtual Maven repository, add terminal
coordinates, and select a transitive graph or a classpath walk and scope.
Coordinate completion searches the selected repository's already known, authorized
artifacts; arbitrary coordinates and ranges remain accepted for on-demand proxies.

The graph browser offers terminals, solutions, version clashes, unresolved,
incomplete and filtered entries. Expansion is per occurrence; cycles stop traversal.
The detail pane shows selected versions, requested coordinates, scope and Reasons.
**Open artifact in new tab** uses the existing artifact/part browser.

The UI and remote consumers use the same modeled `ResolveArtifacts` service.
The server composes mc's existing resolver interfaces with a direct Pocidade backend;
no loopback HTTP or mc-core model modification is needed.

Parsed DeclaredArtifact models are shared by SHA-256 of the selected POM content,
including across repositories with identical bytes. Authorization and repository
selection precede this lookup. Each use receives a model copy and its current
request-local Resource; shared entries retain no Resource or persistence session.
The bounded parent cache holds at most 10,000 parsed models without time-based
expiry. Reuploads select a new content hash; deletes remove addressability, not the
validity of previously parsed immutable bytes. Capacity eviction still bounds memory.

The selected physical StoredRepository and part path own a small address-to-content
reference (bounded to 20,000 references), rather than each composite/view creating a
new declared-model namespace. A selected physical reference is backed by the
current inventory revision/hash. A bounded (20,000 entry) lightweight selection index
may reuse that proven selection across new scopes only when the complete role/policy/
view binding and repository journal generation match. The shared physical reference
is checked again for revision agreement; eviction falls back to ordinary lookup.
Only published immutable POMs participate; metadata freshness and definition walks
retain ordinary selection. These are references, not another model cache per entry point.
The original declared model is also interned inside private compiled snapshots,
so those snapshots do not retain one original-POM copy per scope. Public results
remain independent deep copies.

Parsed Maven metadata is shared by content SHA-256 too, bounded by 100,000 stored
version entries. Freshness, selection, policy and view projection run before its
lookup; changed or differently filtered XML selects a different hash. Cached
metadata models are cloned before use, including their mutable version objects.

Resolver file access now creates lazy request-local Resources after an authorized
inventory lookup or an unchanged policy-and-generation-bound selection. A parsed-document hit performs no download-resource lookup and
opens no payload. Cache misses and Prepare still open through the ordinary API,
checking the selected revision and current authorization at stream-open time.

Successful compiled artifacts and dependency/range results are reused within a
validated explicit freshness scope. A repository journal generation change also
invalidates these interpretations, including publication/deletion within a scope.
The initial implementation conservatively uses the global journal sequence: an
unrelated repository write can cause extra recompilation, never stale reuse.
Scope validation still checks roles, policies and views on every top-level call.
New scopes reuse parsing but perform their own range/compilation decisions.
Negative and invalid results remain request-local. Cached models are copied for
concurrent callers and preserve the precise POM/parent/BOM/range-input provenance
for Prepare, including hits in mc's operation caches; unrelated terminal inputs are
not retained in a compilation entry. Replayed payloads
are opened lazily through the current authorized backend. Definition/view compilation
uses the shared parsed content cache but keeps its compilation decisions local to
avoid recursively opening a scope while that scope's views are being established.

Compiled entries expire after five idle minutes and are bounded by 100,000 recorded
input references; dependency entries are bounded to 20,000 with the same expiry.
These are per-replica acceleration caches, not durable state or shared SQL sessions.

Select any graph node and choose **Analyze dependers** to browse its incoming
references back towards the terminal requests. The browser uses mc's existing
`dependers`, `parentDependers` and `importers` relationships in the completed
resolution, including edge scopes/ranges and cycle detection. **Browse dependencies**
switches back to forward navigation from the selected artifact. No new resolve or
repository query is made for either direction.

### Resolver workspaces and analysis tabs

The **+** beside Resolve Maven dependencies opens another independent resolver
workspace. Each keeps its own inputs, result graph and nested analyses. Workspace
titles identify the first terminal after resolving.

Within one result, fixed tabs show **Terminals**, **Solutions**, **Clashes**,
**Unresolved**, **Incomplete** and **Filtered**. Terminals default to dependencies;
Solutions and problem lists default to dependers. Every tab exposes four independent
linkage flags: Parents, Imports, Dependencies and Dependers. Parents and Imports
start off; Dependers includes incoming parent, import and dependency relationships.
Inline node actions open another configurable node tab or browse the artifact/parts.
Each analysis retains its own options, selection, expansion and scroll position.
These operations do not resolve again or fetch repository data.

Repository, Walk and Scope use compact label/value rows; terminals share a header
with the add action. The left pane holds request inputs and selected-node details; the right pane holds
result tabs, always-visible Graph Options and Display Options toggle badges and the scrolling
tree. Display badges control Dependency, groupId, Scope and Type; graph badges control
Dependencies, Dependers, Parents and Imports. All node actions share one adjacent
column. Option groups wrap together when necessary rather than hiding in a menu. Display options change
labels in existing tree items without rebuilding the tree. The tree uses Artifact (solution), optional Dependency and Actions columns. Solution
and requested versions are always visible. If groupId/artifactId match across the
columns, the dependency shows only the requested version/range (full coordinate in
its tooltip). A differing artifactId is shown in the dependency column; a differing
groupId is always shown on both sides. Shared groups are omitted on the right,
independently of the groupId badge. The badge forces groups on the left; groups also
appear there when needed to distinguish visible artifacts with the same artifactId. Arrows
point from the depender to its request, or from a request to its solution. Enabling linkage flags
preserves expanded paths; disabling an enabled linkage collapses the tab back to its
entry artifacts and clears selection. Relationship-based path identities prevent
newly enabled links from transferring expansion to unrelated nodes.

Coordinate styling uses contrasting blue, green and gold tones on white. Terminal
editors preserve plain-text editing/copying. Exact-version resolution links beside
artifact versions and in artifact headers open a prefilled resolver with the owning
repository; the normal artifact links still open the existing artifact browser.

### First executable bulk transfer

`BulkDownload` transfers structured conventional/named part addresses through existing
Web-RPC `CallStreamCapture`s. Each has optional expected revision/SHA-256 and receives
its own reasoned result, size and SHA-256. The prototype client streams straight to
locked temporary files, verifies the final result and commits atomically. A live
HTTP smoke test succeeded with client StreamPipe creation forbidden. No custom
servlet or decoder was needed. See [the transfer contract and repeatable smoke command](design-sketch/bulk-download.md).

Bulk transfer uses Web-RPC captures and writes verified content through the normal
MC cache/locking path. Its streaming captures are not a generic JSON file-download
endpoint.

### Resolution preparation and typed mc protocol client

`PrepareResolution` now returns a graph-free descriptor manifest, exact identities,
known part inventories (with completeness flags), conditional invalidations and
per-entry Reasons. It is distinct from `ResolveArtifacts` and is mapped at
`POST /api/v1/pocidade/prepare`. Parent/BOM/metadata inputs are collected from actual
resolver reads; descriptors carry revisions and SHA-256 for the subsequent Bulk call.

Devrock's built-in `pocidade-mc-client` is selected by the
`ResolvingMavenHttpRepository` type. Its Prepare -> Bulk flow is tested over real
Web-RPC and integrates with the normal MC walk, cache invalidation and PartEnricher.
Ordinary Maven repositories retain their existing behavior. See [the precise contract and implementation
status](design-sketch/resolution-prepare.md), including build order and smoke command.

Repository configuration now uses a stable `Repository` identity with an owned
`RepositoryNature`: NativeNature, ProxyNature, CompositeNature or ViewNature.
Historical repository subtypes are migration contracts only. See
[the nature model and upgrade notes](design-sketch/repository-natures.md).

### Publishing

Use the modeled `PublishRepositoryPart` request (Web-RPC or POST `/api/v1/pocidade/artifacts/publication`) with structured conventional/named coordinates and a Resource. Maven clients PUT directly to `/maven/<repository>/<Maven path>`. Native and proxy stores accept local publications; no upstream write-through occurs. Composite/view repositories do not accept uploads. Policy action `publish` controls access.

An identical immutable part upload is idempotent; differing bytes return409 `PublicationConflict`. Metadata keeps separate local/upstream contributions and is merged for delivery, including automatically known local versions. Checksums in headers and generated metadata sidecars describe downloaded bytes. `maxPublishPartBytes` defaults to256MiB. See [publishing design](design-sketch/repository-publishing.md) for checksum-sidecar handling and snapshot rules.

### Proxy synchronization

Saved proxy repositories have a **Synchronization** administration tab. Start prefill, inspect progress/failure, pause, and resume through the modeled API or UI. Jobs/checkpoints survive process restarts; interrupted jobs can be resumed once their lease has expired. Credentials can be repaired without discarding completed files.

Artifact discovery requires a configured artifact-index or Pocidade API change source. HTML/Pocidade reflection retains literal filenames. The mc GitHub adapter currently reflects conventional parts and reports its incomplete file coverage explicitly. `RepositoryInventory.completePartInventory` prevents a cache or legacy server from claiming full file reflection. Completed prefill does not authorize upstream removal. See [sync design](design-sketch/repository-sync.md).

Proxy downloads now verify upstream checksums before storage: use a supplied checksum header, otherwise the first available Maven checksum part. Missing, malformed or mismatching assertions stop ingestion with a modeled Reason. Syncs also verify legacy cached content and record upstream proof separately from calculated hashes; old checkpoint completion is reset on resume. See [sync verification](design-sketch/repository-sync.md#upstream-checksum-verification-2026-11-21).


## Cleanup preview

The administration entry **Cleanup** manages named retention policies and can open a durable cleanup operation. Its selection is prepared in the background and manual execution waits for confirmation. The separate synchronous preview remains read-only. In **Manage repository → Deletion → Schedule settings**, local native Maven repositories can select a policy for automatic cleanup, in addition to an optional candidate-selection rule. Policies target native Maven repositories and combine coordinate patterns, candidate version ranges, newest-per-major/minor protection, minimum upload age, release markers and freshly resolved repository-view protection. Historical view artifacts can be added as explicit roots without publishing view endpoints.

Results distinguish protected versions, candidates and undetermined versions, with typed protection reasons and view dependency paths. A failed required protection source never creates cleanup candidates. Preview snapshots survive restart and retain their original policy and findings; they are inspection records, not future execution authorizations. Results support pagination, filtering, sorting, resizing, normal artifact/resolver navigation and contextual help in all eight interface languages.

Current scale boundary: at most 10,000 selected versions and 256 protection roots per synchronous preview; serialized snapshots are bounded to 32 MiB. Artifact/part reads use pages; simple literal/prefix coordinate expressions use database predicates, and part queries only address selected coordinates. Other regexes and semantic ranges are evaluated in Java. Latest-version protection additionally examines published versions outside the candidate range for the selected artifact families. Querying a result does not re-evaluate views. Larger durable cleanup selections run within the existing deletion operation and have paged inspection. Scheduled executions skip interactive confirmation, freshly evaluate view protection and retain a frozen policy snapshot per run.


## Reusable selection rules

The Selection rules workspace manages global and repository-owned rules using the same editor as the chooser dialog. Metadata is relational; each operational expression is a versioned serialized model document with a small transactional reference index. Operational types live in the independent pocidade-rule-model and are absent from the configured persistence model.

The editor offers syntax coloring/completion, inline validation, stable-reference insertion through a full management chooser, copying, usage navigation and known-inventory preview. DSL text and modeled expressions are accepted by the same API validation path. Global rules reference globals; repository rules reference globals and the same repository, with explicit qualification for name collisions. References survive key renames; cycles, revision conflicts and deletion of referenced rules are rejected. Scope changes use a copy.

Current preview boundaries: 100,000 known versions, 256 view candidates, 256 referenced rules, 64 reference levels, 32 embedded expression levels, 2,048 expression nodes and 1 MiB serialized rule documents. requiredByViews confirms names through repositoryview.yaml, resolves view definitions freshly and selects known versions from their references/filters. Preview may fetch definition files but does not perform a full upstream sync. Sync/import/deletion execution uses the same reusable selection rules. For local native cleanup a retention policy is an additional protection layer: candidates must pass the rule and remain unprotected by the policy.


Payload storage, access budgets and the local file cache are described in [ResourceSource access](design-sketch/resource-source-access.md). The local app keeps JDBC blobs as its authoritative storage.

## Physical repository memory and metadata preferences

See [repository memory](design-sketch/repository-memory.md) for configurable warm-up,
structural caching, bounded commit notifications, journal recovery and administrative
cache purges. Physical records and parsed content are shared across entry points;
permission checks remain request-specific. Payload storage remains authoritative.

Optional metadata dominance filters on stored natures and composite delegation edges
follow MC's finding-first preference: a nonempty authorized preferred version result
suppresses later metadata contributors; absence keeps normal fallback. Positive local
knowledge is available as `KnownArtifactFilter` only in dominance expressions. Existing
repositories keep ordinary merging until a preference is explicitly configured.

### Interactive resolution operations

The existing synchronous `ResolveArtifacts` request remains available. The admin resolver now uses `StartResolutionOperation`, `GetResolutionOperation`, `GetResolutionOperationResult`, `CancelResolutionOperation` and `ReleaseResolutionOperation`. Web API mappings are below `resolve/operations` in the existing Pocidade API domain.

Operations and their result graphs are held in bounded owner-local memory, not in the repository operation tables used for sync/deletion. An AES-GCM authenticated encrypted token carries the operation UUID, owner app/node, boot incarnation and absolute expiry. It contains no address in clear text. Every request still checks the authenticated user and exact role context; the token grants no access. Another replica delegates through trusted live-only Unicast. The peer envelope is bound only in the internal domain and requires a trusted context. There is no owner discovery multicast, owner cache, sticky session or HTTP redirect.

Configure `resolution-operation-configuration.yaml` on every replica:

```yaml
parallelism: 2
maxOperations: 16
maxOperationsPerUser: 4
retentionSeconds: 60
timeoutSeconds: 300
maxLifetimeSeconds: 3600
activeKeyId: current
tokenKeys:
  current: '${POCIDADE_RESOLUTION_TOKEN_KEY}'
```

Keys are Base64-encoded 32-byte AES keys, supplied through deployment secrets. All replicas must share the key ring. Keep old keys during rotation until their tokens have expired. An empty key ring generates an ephemeral per-start key for local single-instance use only. Cross-replica use also requires the configured trusted Web-RPC casting carrier and mTLS listener described in the Reflex casting module README.

A maintenance timer runs every second. Completed results expire after 60 seconds without authenticated access; polling renews this idle lease, but not the execution deadline or the absolute token expiry. At capacity, older completed results can be evicted; active work is never evicted to make room. Closing the platform cancels work, stops the timer and clears retained entries. A new boot invalidates old owner tokens.

Result retrieval is repeatable until explicitly acknowledged. The UI releases the operation only after the graph has been decoded. If the response or acknowledgement is lost, idle expiry is the fallback. Cooperative cancellation is acknowledged only after the resolver has returned and its MC worker pool has terminated. An in-flight bounded I/O request can delay cancellation; interruption is not an assertion that remote side effects were undone.

MC exposes optional transport-neutral `OperationControl` through `OperationContext` attributes. Progress and cancellation survive context derivation and parallel dispatch. Calls without this control retain the existing synchronous behavior. The UI polls one status request at a time, uses revisions for compact unchanged replies, backs off on unchanged progress and pauses hidden resolver tabs. No SSE or WebSocket connection is required.


The web resolver now owns freshness per resolver tab. The first resolve opens a scope, subsequent resolves reuse it, and **Refresh repository state** opens a new scope and resolves again. Visible tabs renew scope leases without refreshing repository data; age colors track the last actual refresh. Expired scopes reopen automatically on the next resolve and repository changes reset the tab scope. This is a freshness/cache context rather than a database snapshot. Terminal completion uses `CompleteArtifactCoordinates` (`artifacts/completion`): known authorized groups ending in `:`, artifacts ending in `#`, then versions. Its common prefix is computed over all matches independently of the twelve displayed proposals. Full behavior is documented in the eight-language resolver help.


`RenewResolutionScope` rotates the lease token while retaining logical scope identity, metadata-once state and compilation cache keys. Existing admitted work shares the renewed lease; expired old tokens remain invalid for new external calls. Terminal Tab completion follows the common prefix of full known coordinates across unambiguous group/artifact/version boundaries. Inactive analysis tabs are built on demand and then retained. Compact terminal fields favor the artifact section when blurred, with the canonical value preserved for editing/copy and in a tooltip. The status strip offers configured server-side sign out.

### Upstream cleanup

A saved proxy has a dedicated **Upstream cleanup** management tab. Local deletion and
upstream cleanup are separate targets, histories and schedules. Configure separate
administrative credentials in that tab; regular proxy credentials remain read-only
from the cleanup operation's perspective. Passwords are confidential, never returned
by status requests, and are removed after verified repository takeover.

`PlanRepositoryDeletion.upstream=true` selects this mode; omitted/false retains local
behavior. A client UUID `idempotencyKey` makes repeated compatible submissions return
the same operation. Manual previews freeze the actual upstream selection and require
confirmation of its revision. Selection rules select versions to DELETE; protection
must be expressed as exclusions (`not latest(...)`, `not requiredByViews(...)`). The
source's own artifact-index family is protected. Existing structured `CleanupPolicy`
previews remain a separate inspection feature, not an implicit deletion authority.

Provider expertise is selected by `ProxyNature.upstreamAccess`, independently of its
change-feed capability:

* GitHub: checkpointed GraphQL catalog, then stable numeric REST version identities;
  no rewriting of GitHub's synthetic Maven metadata.
* Maven HTTP: declared complete artifact-index, DELETE of the version directory,
  strong ETag/If-Match metadata updates grouped by groupId/artifactId, and regenerated
  checksum sidecars. Unsupported directory deletion or conditional writes fail closed;
  there is no guessed destructive fallback.
* Pocidade API: bounded exact selections become durable, idempotent deletion operations
  in the owning repository. The child route is committed before submission. Confirmation
  verifies coordinates as well as count; partial cancellation returns explicit completed
  rows. Its own deletion service maintains metadata and change cursors.

A configured artifact-index receives deletion records. Fixed indexes use conditional
writes; versioned indexes publish a new integer version. Pending publication bytes,
checksum work and metadata repair survive restart in CLOB checkpoints. Republished
coordinates are retained rather than removed by a late repair.

The caller needs repository management and `deleteUpstream` permission for each selected
version. Actor roles are captured for scheduling and checked against current policies
before remote mutation. Preview, administrative HTTP calls and streaming run outside
persistence locks. Operations retain the existing database lease/single-worker protocol.
A mutation-attempt marker is committed before remote calls, so a lost response cannot
make recovery history disposable. Cancellation reconciles uncertain attempts and drains
required metadata repair; pause/shutdown retains it for continuation. Pending repair
blocks competing repository work and history expiry/removal. Automatic schedules execute
without interactive confirmation and use the same frozen-selection/recovery machinery.

Tests use isolated H2 data and fake upstream transports. No live upstream cleanup is
part of the test suite or local application update. Contextual help covers this workflow
in all eight supported languages.



## Dependency imports

Open **Maven → Dependency import** to choose a source repository, a storage target and terminal dependencies. Sources may be native, proxy, composite or view repositories; a Remote source adds upstream access without storing fetched artifacts itself. MC performs the dependency/classpath walk. The operation saves the concrete resolution, discovers parts, pauses for license review and then transfers verified files, with up to five concurrent parts. Existing target parts are skipped and known checksum differences are conflicts. Pause/resume preserves exact versions and committed files. The saved dependency and depender graph can be opened in the resolver; its artifact links point to the import target. Deleting operation history also deletes its owned analysis resource.

The operational cleanup planner handles selections exceeding the synchronous preview limit, keeps a frozen protection policy and exposes the selected versions through paged inspection. Temporary planning records are reclaimed after terminal completion while selected results remain available until history removal. A single artifact family and provider inventory lists are still materialized in memory during preparation; this is not a constant-memory import of an arbitrarily large upstream catalog.


## License

Pocidade is licensed under the [Apache License, Version 2.0](LICENSE). All artifacts inherit the license declaration from the group parent POM. The web application also includes the full license as `LICENSE.txt`.

## Scheduled retention protection

Local native Maven deletion schedules may reference `cleanupPolicyName`. The selection
rule chooses candidates; the policy protects retained versions. Immediate execution
from repository management passes both saved values to the normal reviewed operation.
Every automatic occurrence freezes the current policy, resolves required views freshly
and applies the existing guarded deletion/payload-reclamation workflow. A missing policy
or incomplete protection never falls back to unrestricted deletion. Referenced policies
cannot be deleted or retargeted; existing disabled schedules with damaged references
can still be disabled for repair. See the [workflow closure record](design-sketch/maven-functional-completion.md).

### Shared build freshness and warm local caches

MC accepts an optional caller-owned freshness identity via
`DEVROCK_RESOLUTION_SCOPE`, JVM property `devrock.resolutionScope`, or the typed
`ResolutionScopeAttribute` on an `OperationContext`. Explicit operation attributes
win. In hc-build the `BuildOptions.resolutionScope` option establishes the identity
for the whole step sequence, parallel build workers and launched child processes.
Use a unique value for each pipeline run **and attempt**, and the same value for its
steps. For example, a pipeline can export:

```sh
export DEVROCK_RESOLUTION_SCOPE="${GITHUB_RUN_ID}-${GITHUB_RUN_ATTEMPT}"
```

This ID is not a credential and is not sent as the server's opaque scope token.
Each typed Pocidade repository obtains and stores its own authenticated lease under
its local MC cache. Commands sharing that cache and identity reuse the lease;
separate machines without shared client state establish independent leases. The
lease requests one hour and renews near expiry on repository activity or when a subsequent command opens it.
An expired or damaged existing lease fails explicitly; choose a fresh ID rather
than silently changing freshness halfway through a build. There is no background heartbeat during an idle period or a single blocked call;
activity must reach the repository before its lease expires.

Successful, complete Prepare responses also leave bounded, checksummed model
proofs under `.pocidade`, separate from artifact payload files. A warm operation
can reuse descriptor hashes and part inventories without another transitive
Prepare. Missing descriptor files are still fetched and verified in bulk. A new
scope first checks the cursor and batches validation of metadata actually used by
the preparation. This is necessary for upstreams without a reliable change feed;
a cursor alone cannot prove their ranged inputs unchanged. Servers without the
metadata-proof capability conservatively retain the old Prepare behavior.

Visible changes or changed metadata invalidate these interpretation proofs,
including descriptors derived through ranged parents or BOMs. The initial
implementation invalidates the combined proof conservatively rather than keeping
a persisted reverse dependency graph. Existing payload files remain available for
hash-verified reuse. Generation checks prevent a late writer from resurrecting an
invalidated proof. Incomplete results and failures are not retained as reusable
preparation proofs. View cursors omit concrete versions excluded by the view, while
coarse changes without a version remain conservative.

A shared freshness scope avoids repeated updates; it is not a transactional
snapshot of the entire mutable filesystem cache or all external Maven servers.

### Shared resolver protocol ownership

`com.braintribe.devrock:extended-maven-api-model` contains only the MC-facing
repository protocol. Its minimal common reasons live separately in
`com.braintribe.devrock:extended-maven-reason-model`, so persistence models do not
inherit service requests through their reason dependency. The artifact `com.braintribe.devrock:pocidade-mc-client` implements the MC
integration. The repository type is `ResolvingMavenHttpRepository`.
The Pocidade API model depends on that protocol and adds administration, rules,
operations and application-specific resolution views. Devrock has no dependency
on the Pocidade application group. Java identities of the moved protocol types
remain unchanged. The local example accounts are development fixtures only.

Initial publication is a development preview. The shared Devrock protocol and MC
client are published independently of this application. A complete server build
also requires the matching Platform changes for live-only unicast, application
incarnation IDs and canonical-path configuration. The application declares minimum versions for these Platform and GM extensions.
Publish those prerequisites before publishing this application; the MC/SDK release
is independent of the Pocidade server release.

## AWS production setup

See [pocidade-prod-setup](pocidade-prod-setup/README.md) for the PostgreSQL/S3
configuration contract, EKS runtime properties and co-located image/rollout callers.

### Instance branding

An optional organization logo can be configured in `pocidade-configuration.yaml`:

```yaml
brandingLogoUrl: /pocidade/organization-logo.png
brandingName: Your organization
```

Package the image with the setup or stage resources. The browser receives these
public branding settings through its runtime configuration and displays the
organization logo below the Pocidade wordmark on the sign-in screen and in the
navigation. Without a logo URL, the standard appearance is retained.
