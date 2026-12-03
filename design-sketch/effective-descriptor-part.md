# Effective descriptor synthetic part

Every successfully compiled versioned Maven artifact can expose
`<artifactId>-<version>-artifact.yaml` in its version directory. The filename is reserved: it
cannot be uploaded or deleted independently. Its classifier/type presentation is
`artifact` / `yaml`, with a conventional Maven filename and a normal preview/download.

Structured addressing uses classifier `artifact`, type `yaml` and the artifact version;
this generated part is conventional, not a literal/non-conform file. Natural ordering
puts it before the POM and archives; historical `publish-complete` markers come last.

The part appears in the admin API's normal sorted/paged part list and in normal Maven
directory inventory/HTML. The existing preview panel renders syntax-highlighted YAML.
For example:

```
/maven/composite/org/hibernate/orm/hibernate-core/7.4.17.Final/hibernate-core-7.4.17.Final-artifact.yaml
```

Normal APIs remain the hub: Maven REST uses inventory/download services, and the admin
UI uses ListArtifactParts, PreviewArtifactPart and DownloadArtifactPart. Generated
content goes through repository/content permissions and the compiler's ordinary
authorized POM/metadata reads. A caller cannot obtain the descriptor by bypassing
restrictions on its compilation inputs. Browsing and downloading the generated
classifier/type are checked separately. Read-only generated parts have no delete
action. Ordinary original-part browsing remains usable when compilation is unavailable.

The compiler setup is shared with ArtifactResolutionService; descriptor requests
invoke only direct compilation, not a transitive dependency walk. Existing scope,
freshness and compiled/declared caches remain authoritative. Optional dependencies
and version expressions are retained. Stability is exposed through the inventory part
`immutable` flag, not as descriptor content. It requires exact, non-snapshot compilation
inputs throughout the parent/import closure; ordinary dependency ranges do not affect it.

The logical revision is `effective-v1:<semantic-fingerprint>`. It comes from the
Devrock model traversal, not from YAML bytes. Inventory `checksums.sha256` and the
download checksum headers refer to the actual YAML representation. The logical
artifact/path-to-revision binding can change after a parent range refresh or reupload;
the generated content associated with a particular fingerprint is immutable. Thus the
logical URL is marked mutable when those compilation inputs can change. Reuploads
and deletes still use the existing invalidation mechanisms.

The primary effective-descriptor cache holds the typed `EffectiveArtifact` model and
its semantic fingerprint. Model content is shared by fingerprint, independently of
repository names and scopes. Address bindings remain separate: policy/view binding,
journal generation, scope identity and GAV identify the current model. Exact, stable
compilation closures can share their binding across scopes; ranged parent/import
closures retain scope-owned bindings. Dependency ranges inside the descriptor do not
destabilize the descriptor itself. Bindings retain successful compilation-input stamps,
not sessions, stream providers or original compilation graphs.

Prepare publishes its already computed model into this cache. A subsequent bulk
lookup in that scope reuses it without compilation, projection or fingerprinting.
Implicit requests validate mutable input stamps through ordinary repository reads;
unchanged inputs reuse the model without reparsing/recompilation. This preserves the
existing metadata freshness window rather than adding a second sliding TTL. A failed
validation is returned as a Reason and never turns into a successful cache hit.

YAML bytes and SHA-256 are a separate, expendable 32 MiB rendering cache. Model-only
consumers can obtain an independent typed model or construct a `CompiledArtifact`
without serialization. Evicting rendered bytes causes serialization only. Shared
internal models are not exposed for mutation. Both model and binding caches are
bounded; stable bindings have no arbitrary freshness expiry. Purge/cluster invalidation
clears bindings; journal-generation keys also prevent reuse after missed notices.
An invalidation epoch fences in-flight publication into the previous cache generation.
Full document purge also clears effective models and rendered bytes. No generated
resource is persisted.

After a fresh compilation has validated its selected closure, a bounded cache maps
the complete input proof (root identity plus sorted input paths, physical owners,
revisions and verified SHA-256 values) to the effective model fingerprint. Thus a
ranged parent is selected again in a new scope, but an unchanged selected closure
does not require another model reduction/fingerprint calculation. Unknown hashes,
failed compilations and incomplete input proofs are not admitted. A changed input
selects another proof; full document purge clears this proof cache too.

Normal Prepare part inventories omit generated descriptors to avoid recursion.
An explicit effectiveDescriptors request adds actual descriptor stamps to the
descriptor transfer list instead; it does not materialize parts just for listing.
Sync and dependency-import inventories skip the part because the target can reproduce
it; they do not attempt to publish the reserved filename as user data.

Prepare uses the normal MC walk but skips public-analysis graph detachment and
license inspection. The internal result is consumed only by preparation; its final
modeled response still strips resource providers and artifact-valued graph context.
The full resolver/UI/import paths retain their ordinary detached analysis and
license results.

Descriptor transfer planning first reuses verified local files, then groups misses
by their actual uncompressed byte sizes, up to 32 MiB per call. The server advertises
its streaming entry bound in Prepare (`maxBulkEntries`, currently 2048). An older
server with no capability value retains the legacy 256-entry client bound. Unknown
sizes reserve 16 MiB each, matching the maximum buffered descriptor size; the total
descriptor buffer remains bounded at 64 MiB. Server byte budgets, capture identities
and checksum validation remain enforced. This removes count-driven fragmentation
for small descriptors without increasing payload-download concurrency.

The MC Wire shares a single-use bootstrap scope handoff per configured repository.
Startup opens the initial transitive freshness scope and commits its cursor deltas
before ordinary cache reads; the first operation can consume that valid scope instead
of issuing another open immediately after a separate changes request. No static or
cross-Wire session registry exists. Later independent operations open their own
scopes, and expired/mismatched-root handoffs are discarded. Repository implementations
without this optional wiring retain their existing bootstrap behavior.

Shared model, codec and codec tests live in the Devrock group as
`effective-artifact-model`, `effective-artifact-codec` and `effective-artifact-codec-test`,
with parent, licenses, build and Eclipse descriptors. The YAML scalar writer extension
lives with the general GM marshaller, not in the repository application.

Dependency usage is grouped in `EffectiveDependency.selector`: the selector subtype extends the artifact address with scope/type/classifier and has its own scalar codec. Thus exclusions and other additions do not expand the selector into separate coordinate/scope fields. Simple dependencies remain whole scalars.

Unscoped synthetic-descriptor reads retain ordinary metadata-window semantics; they do not open fresh transitive scopes or force an upstream index refresh. Explicit scopes still share compiled/dependency caches; unscoped compilation keeps physical declared-content caching but does not reuse scope-dependent compilation decisions across requests. Virtual checksum sidecars are opt-in inventory rows (`includeChecksums=true`); normal HTML shows their download links in a separate open table section, with base-part hashes always available.

MC consumer boundary: classpath operations on ResolvingMavenHttpRepository request
compact descriptors explicitly. Prepare returns addresses, byte hashes and revisions;
YAML payloads remain a separate bulk transfer. Only dependency-relevant metadata and
self-contained descriptors are prefetched, not parent/import-only inputs. Matching
local descriptor files are reused by hash. The generic mc mixer retains origin order
and writes the actual artifact:yaml part through its normal locked cache path.

The repository extension is optional; ordinary repositories and structural/import
walks keep the POM path. Set useEffectiveDescriptors=false on ResolvingMavenHttpRepository
for a POM-only compatibility control. EffectiveArtifacts.compiled reconstructs
operational dependencies, ranges, scopes, classifiers/types, exclusions, tags, parts,
processing instructions, global exclusions/dominants and redirects. It intentionally
does not recreate original parent/import, license or build-property graphs. Its
origin identifies the synthetic descriptor, not the original POM. Consumers requiring
that original declaration information must use the POM path; dependency-import and
license review continue doing so. This is a dependency-walk projection, not a build
model or a substitute for complete original-POM introspection.

Direct compact compilation also works without starting a transitive Prepare. Parent
and BOM compilation explicitly request original descriptors and use a separate
operation-cache partition, so an earlier compact lookup cannot hide inherited
properties. Relocation aliases retain their target coordinates; the ordinary mixer
resolves the target and preserves local repository priority.

The transitive analysis records the descriptor actually consumed (`artifact:yaml`)
using operation-owned provenance. It does not fetch a POM merely to populate the
analysis artifact's parts. Prepare projects already compiled walk candidates when
available, after checking the selected repository branch and descriptor permissions;
this avoids compiling every solution again just to calculate transfer stamps.

Compact Prepare captures the actual walk-compilation candidates before version
mediation removes entries from the final solutions. Their compiled models and input
provenance remain available for projection, including on scope-cache hits. Metadata
coverage follows all observed candidates and their dependency references. Parent/BOM
compilations are distinguished through MC's original-descriptor operation marker:
inputs used only for compilation are folded into the effective model, while a parent
or BOM also visited as a walk candidate is still prepared in its own right. Prepare
does not infer this distinction from membership in the final solution list.

Local smoke measurements after the browse fixes (same authenticated REST URLs):
composite root warm 336–366 ms versus 643–784 ms before; oscache/2.1 directory warm
63–96 ms versus 580–837 ms before. First requests after restart were 3123/1274 ms;
these are cold-start observations, not directly comparable warm benchmarks. The root
still enumerates the catalog; the next optimization there is a bounded, invalidated
hierarchical inventory/projection, not a blanket cache of authorization decisions.

REST text preview uses `action=preview` for known text parts: unchanged bytes, text/plain UTF-8 and inline disposition, with the same checksum/ETag and range semantics. Canonical downloads retain their proper media type (including application/yaml). HTML exposes native icon links in a narrow Actions column. Preview opens a new tab and supports Ctrl/Cmd and middle-click. Action hrefs use single quotes so legacy inventory scanners retain only canonical download links.

Listings advertise synthetic outputs as `potential=true` and do not compile/serialize
an effective descriptor or merge Maven metadata just to describe that output. Size,
revision and checksums may be absent; fixed checksum-file sizes may be known without
materializing bytes. Actual file lookup/preview/download materializes the requested
part and supplies its concrete revision, stability and checksums. Prepare's part
inventory also distinguishes potential outputs from the actual descriptor inputs it
read during resolution. No revision is invented for an unmaterialized output.

Browse catalogs are bounded physical-repository projections, shared across composite
names and roles. Directory readers reapply live routing and authorization. Root catalogs
can answer narrower coordinate queries and coordinate-only presence checks; loaded name
catalogs can prove negative lookups without another SQL query. Unselected release marker
collections remain explicitly absent, rather than pretending to be empty. Content changes
invalidate catalog entries in bulk per physical owner, with durable journal repair for
missed cluster notifications. Cache eviction causes a DB fallback, not false absence.
