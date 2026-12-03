# Resolution Prepare: first executable protocol slice

This is the slim preparation API, distinct from the existing graph analysis API.
It does not return an AnalysisArtifactResolution and does not change the authority
of mc's normal local walk, installed artifacts, codebase/workspace overrides or
repository ordering.

## Implemented

`ResolvingMavenHttpRepository extends MavenHttpRepository` is added to mc's existing
repository-configuration-model. It carries `apiUrl` (the full Web-RPC endpoint)
and logical `repositoryName`; user/password follow the existing repository contract.
Its probing/rest-support defaults are `none`. The optional Java artifact
`dev.hiconic.pocidade:pocidade-mc-client` selects explicitly by this modeled type;
plain Maven and offline repositories do not trigger API discovery.

Example configuration shape:

```yaml
!com.braintribe.devrock.model.repository.ResolvingMavenHttpRepository
name: public-alias
url: http://localhost:8097/maven/demo-open
apiUrl: http://localhost:8097/rpc
repositoryName: demo-open
```

The configured alias and server repository name are intentionally different. A future
cache installer must use the mc alias for repository-specific metadata/availability
files and the server name only in API requests. Do not copy physical delegate names
into client cache provenance.

`PrepareResolution` takes repositoryName, terminal coordinates/ranges, mode
(`dependencyGraph` or `classpath`), scope, exclusion behavior and optional parent/import
traversal. It uses the same server compiler/resolver as graph analysis internally.
Each lookup records the actual POM/metadata revision, pins the read to that revision,
and retains request-local knowledge only. Parent/BOM/mediation inputs are therefore
captured even if they are absent from the final solutions.

`ResolutionPreparation` contains:

- repositoryName, preparationId, elapsedMillis, complete and optional aggregate Reason;
- terminals with prepared exact identity or failure;
- descriptors with structured address, revision, SHA-256, size or per-file failure;
- maxBulkEntries, the server's accepted entry bound for subsequent descriptor bulks
  (zero/missing retains the legacy client limit of 256);
- relevant versioned identities with known part inventories;
- conditional invalidations triggered by changed descriptor revisions.

Part inventories are logical, filtered, caller-visible projections through the normal
inventory API, not raw physical storage records. Each part has address, available
checksums, size/revision and a Reason if browsing is allowed but downloading is not.
Native eligible branches can yield complete inventories. An eligible proxy makes the
inventory incomplete, even when it has cached a POM: a cached subset is not proof
that no further upstream parts exist. Current change-source artifact inventories do
not automatically prove complete *part* inventories.

An unknown seed does not discard successful seeds. A partial preparation is a satisfied
modeled response with complete=false and Reasons; malformed requests or invalid
repositories can still produce an unsatisfied API result. Reasons keep their types,
but embedded artifact context is reduced to identity fields so it cannot pull the
analysis graph or Resource payloads into this response.

Invalidations are instructions conditional on client content state (prefer SHA-256;
use revisions as a fallback, and separately for pinning downloads):

- compiledDescriptor: changed POM input invalidates compiled descriptor state;
- artifactVersions: changed artifact metadata invalidates cached version choices;
- versionState: changed version metadata invalidates snapshot/version state.

An absent local stamp means initialization, not permission to purge unrelated content.
Nothing is globally invalidated merely because Prepare was called. Invalidation/cache
installation is not executed by the protocol client yet.

## Transfer and protocol adapter

The client can select missing/different descriptors and pass their structured addresses,
expected revisions and SHA-256 directly into `BulkDownload`. A change between calls
is a revision conflict, not a silent download of a different state. No graph needs to
be posted back. Normal policy checks apply again when downloading.

`PocidadeRepositoryClient` owns a pooled Java Web-RPC transport, or accepts an injected
modeled evaluator. Credentials are attached only to the configured API origin. It
has no server/RX dependency and does not introduce a second filesystem cache.

The new API is also mapped at `POST /api/v1/pocidade/prepare` for JSON/YAML consumers
and inspection; streaming descriptor transfer still uses the existing Web-RPC captures.

## Validation

Build in order: updated mc repository-configuration-model, Pocidade API model,
pocidade-mc-client, pocidade-rx-module. Existing descriptor files are retained; the new
client has pom.xml, build.xml, .project and .classpath.

52 backend/client tests pass, including five new preparation cases:

- parent/BOM/range metadata capture, hashes and graph-free result;
- successful and missing seeds in one request;
- partial virtual inventory when an unfetched proxy is eligible;
- the modeled mc repository and client through the real service domain;
- plain/offline repository selection and credential isolation across HTTP redirects;
- descriptor manifest passed directly into revision/hash-pinned Bulk.

With the local app running and public demo fixtures present:

```sh
cd pocidade-rx-module-test
hc compile
hc test
java -cp 'build:dist/testReports/manifest_classpath_helper.jar' \
  dev.hiconic.pocidade.demo.PrepareResolutionSmoke
```

The smoke uses the actual configured-type Java client over HTTP/Web-RPC, prepares a
ranged public dependency, validates the native inventory and downloads the exact
announced descriptor bytes. It never writes to the production mc cache. The existing
BulkDownloadSmoke additionally tests locked temporary files, zero client StreamPipes
and atomic commit. The Web-API route and existing resolver UI were checked live.

## Still required before automatic use in the normal mc walk

This slice deliberately does **not** claim that declaring the new repository type
already enables automatic prefill in mc-core-wirings. The API adapter is executable;
the cache/walk/download orchestration is the next integration slice:

1. Introduce explicit resolution-scope lifetime and boundary hooks for local/mixed
   seeds, without bypassing earlier repositories or local installed/workspace data.
2. Compare descriptor stamps, install through mc's cache contracts, and invalidate
   versions, availability/negative markers and compiled caches consistently. Do not
   naively overwrite shared GAV paths from multiple competing repositories.
3. Update per-repository part availability from complete/partial inventories; absence
   from a partial inventory stays unknown.
4. Partition selected missing parts into at most five concurrent bulk calls initially.
   Acquire the existing mc target lock only when each capture opens; recheck then,
   consume/discard if another producer has completed or owns the target, never block
   the response decoder waiting for a lock.
5. Validate, commit independently successful parts and retry only eligible unconfirmed
   subsets with fresh captures, bounded attempts/deadline and typed retry classification.
   Keep normal repository fallback and existing download events.

The older pre-dispatch-lock idea in earlier notes is superseded. Late capture locking
is the agreed strategy. Per-part completion receipts remain a possible later change:
current success/hashes arrive in the final result of each call, so a receiver holding
a target lock must retain it through that result before committing.

Prepare currently uses the existing repository/proxy fetch and metadata projection
behavior. Upstream change-source adapters, explicit scope refresh triggers, production
cache mutation and five-call retry scheduling are not magically supplied by this API.

## Native mc repository expertise — 2026-11-19

This increment supersedes the preceding API-only integration boundary.

ResolvingMavenHttpRepository is registered explicitly in mc-core-wirings before the
MavenHttpRepository factory. Normal ClasspathResolverWireModule consumers now select
PocidadeArtifactDataResolver automatically. The factory uses pocidade-mc-client;
mc-api exposes two small brand-neutral contracts: PreparedArtifactDataResolver and
DirectCacheArtifactDataResolution. mc-core keeps repository order, availability,
metadata aliases and normal target locks. Plain repositories retain their transport.
RepositoryConfigurationProbing skips legacy index/Ravenhurst probing for this type.

Prepare is lazy at an actually selected remote GAV boundary, scoped to the Wire
context. Successful child POMs are reused without another Prepare. Descriptor hashes
reuse verified cached bytes; changed descriptors are staged in bounded memory and
only installed through the selected normal cache path. Earlier codebase/inst/ordinary
repositories retain precedence. Complete inventory absence is unavailable; partial
absence stays unknown. Actual NotFound continues to the next repository. A new Wire
context refreshes metadata and descriptor stamps; this does not introduce a global
persistent-context reset or invalidation protocol.

Payload captures stream directly into a temporary sibling of the normal mc target.
The existing mc write lock is acquired with tryLock only when capture opens. Busy or
already satisfied targets discard/drain the body. Waiting/rechecking happens after
the response decoder completes. SHA-256 and size verification precede atomic commit.
Communication failures have bounded retry; permanent Reasons are retained. Existing
OnPartDownloading/OnPartDownloaded events cover actual descriptor/payload transfers.

Limits: descriptors are bounded to 16 MiB each/64 MiB staged per context; descriptor
calls are partitioned by endpoint count/budget. Payload downloads currently use one
Bulk entry per normal mc download job, with the existing five workers. Partitioning
the entire required-part set into at most five total calls is still a separate task.
No claim of global multi-repository graph or compiled-cache invalidation is made.

Build order: repository-configuration-model + mc-api, mc-core, pocidade-mc-client,
mc-core-wirings. The new wirings dependency requires publishing the Pocidade API/client
artifacts before an external mc release. Everything here is installed locally only;
no commit, push or artifact publication has been performed.

NativeMcRepositorySmoke runs the actual ClasspathResolverWireModule with a codebase
terminal, inst repository and Pocidade API repository. It resolves a ranged public
library, checks alias metadata, JAR cache and mc events. Its Maven URL is deliberately
invalid, proving the native cache path uses the API. Log:
/tmp/pocidade-native-mc-final-live.log. Tests include ordinary precedence/fallback,
changed cached POMs, child prefill reuse and capture contention.

## 2026-11-19 — Explicit OperationContext and walk-scoped Prefill

Supersedes the earlier Wire-context-scoped native preparation. Implemented in devrock
mc-api/mc-core and Pocidade's mc client, locally installed, no commit/push/publication.

OperationContext carries immutable path attributes and a shared OperationStates store.
Derivation preserves the store; newOperation starts a fresh one. Typed identity keys
have atomic acquire semantics; acquired states synchronize their own contents.
Existing resolver signatures remain available; interface defaults accept old external
implementations. Core contextless entry points use fresh empty operations. New overloads
carry the operation explicitly through dependency/version caches, compiler, parent/import
resolution, relocation, mixer candidates and snapshot metadata. Async tasks use explicit
references, not a dynamic thread-local flag for transitive intent.

Each actual transitive walk opens its own operation (inheriting outer attributes) and
sets TransitiveWalkAttribute. DependencyResolutionAttribute preserves the original range
for candidate metadata accesses before local version selection. Compiled/declared and
dependency caches are scoped to this operation; the compiled update predicate remains
supported. The mixer keeps repository selection/order/filter/fallback authority.

Pocidade's operation state owns preparation bookkeeping, staged descriptor bytes and
inventories. Repository instances with equal aliases remain separate. Concurrent branches
share one state and serialize Prepare within that binding/operation. Positive child POMs
avoid repeat Prepare calls. Separate walks refresh even on the same expert and mixer.
Non-transitive POM/metadata/inventory requests do not prepare a graph. Metadata is still
revalidated without index probing; snapshot metadata carries the same explicit context.
Small descriptor bodies are still fetched via pinned Bulk captures and installed only
through the selected normal cache path. Final required-payload bulk scheduling remains
Phase 3, not implemented by this refactoring.

Validation: 60 Pocidade tests, 46 targeted mc tests, all green. Coverage includes range
prefill before version selection, plain metadata seeing a newly added version, no Prepare
on isolated POM requests, shared parallel prefill, separate repository bindings, changed
POMs across operations, and the actual multi-threaded walker preserving custom attributes
while isolating independent walks. Existing dominance/filter/parent/snapshot/download
regressions pass. Actual normal Wire/classpath HTTP smoke against :8097 passes with an
intentionally invalid Maven body URL, ranged remote dependency, alias metadata, cache JAR
and existing download events. Logs: /tmp/pocidade-operation-tests.log,
/tmp/mc-operation-regression-expanded.log, /tmp/pocidade-operation-live.log.

Public contract documentation: git/com.braintribe.devrock/mc-api/OPERATION-CONTEXT.md
(relative to workspace). Existing event-broadcast AttributeContexts transfer remains for
unrelated infrastructure; the new operation does not depend on those dynamic bindings.
External implementations using only old methods must override the new overloads if they
need to forward the explicit operation internally. Pocidade API/client artifacts still
need publishing before an external mc-wirings release. No running app redeployment was
needed for this client/core change; the existing local API endpoint remains usable.
