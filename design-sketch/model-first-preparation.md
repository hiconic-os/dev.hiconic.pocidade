# Model-first MC preparation — investigation, 2026-11-27

Status: investigated against the current client/core and measured with real descriptors.
The model-first protocol and deferred materialization described below are **not implemented**.
Do not confuse this with the already implemented Prepare, descriptor bulk prefill and
final payload bulk transport.

## Why this is promising

The current client receives descriptor stamps and inventories from Prepare, then
`PocidadeArtifactDataResolver.prepareSeed` downloads the descriptor bodies in batches.
The mixer installs selected POMs in its file cache. `DeclaredArtifactResolver` opens and
parses them; the local compiler resolves parents, imports, properties and relocations.

The current 395-solution benchmark performs four sequential descriptor BulkDownload
calls before five parallel payload calls. Gzip helps, but leaves these dependencies.
The 2026-11-27 gzip comparison measures 2.110 s dependency resolution and 3.920 s parts.
Full results: `benchmark/GZIP-AND-MODEL-PREPARE-2026-11-27.md`.

An offline experiment with 546 POMs and 344 cached metadata documents (890 successful
descriptors) finds:

| Representation | Bytes |
| --- | ---: |
| Original XML, concatenated | 3,830,947 |
| Bin2 map of parsed descriptor models | 725,066 |
| Original XML, concatenated and gzip level 1 | 506,091 |
| Bin2 models, gzip level 1 | approximately 148,835 |

The XML warm parse took 24–36 ms; warmed Bin2 decoding 4–8 ms. The first XML parse
took 467 ms. These are local codec observations, not an end-to-end model-first speedup.
The probe is not a complete protocol: original-file stamps, inventories and RPC framing
would still accompany these models. It checks the decoded model count, not compilation
equivalence. Original files must remain available for their unmodeled XML content.

## Keep local compilation and repository selection

Prepare should optionally include **DeclaredArtifact** models and full **MavenMetaData**
models alongside the existing origin/revision/hash information. Do not seed globally
compiled artifacts or final range solutions from the remote graph. Those decisions can
change under codebase/inst repositories, another remote repository or a local parent.

Each participating repository keeps its prepared models in its existing operation state.
The mixer applies its normal filter/order/availability/snapshot logic first. Only after
that selection may the chosen repository supply a model. Clone cache-owned models before
exposing them to the local compiler. Definitive absence and transport/parse failure stay
distinct; a supplied failure must not become an empty successful model.

Versions must use the normal mixer merge and dominance rules. Full metadata models are
preferable to just the selected version: range selection needs the candidate list, and
SNAPSHOT resolution also needs timestamps, build numbers and snapshot versions.

## Concrete extension points

- `DeclaredArtifactResolver.resolve`: an optional modeled-descriptor capability on its
  part resolver, with the existing file parse path as the default fallback.
- `LocalRepositoryCachingArtifactResolver`: implement that capability by performing
  the same candidate selection as the ordinary POM path, then asking the selected
  backend for its prepared declared model. Never bypass local/earlier delegates.
- `acquireUnfilteredVersionInfo` and `ensureMetaData` in that mixer: a prepared metadata
  capability before file installation/parsing, preserving candidate filtering and
  normal version merging. Avoid holding a file lock across remote Prepare.
- `PreparedArtifactDataResolver`: optional capabilities with defaults preserving
  existing third-party implementations. No Pocidade calls in the general walker.

This is a small, explicit change to MC's descriptor acquisition. PartEnrichment alone
cannot remove the earlier POM dependency: the compiler needs a model before enrichment
is entered, and the current mixer eagerly installs the file before returning its data.

## Deferred original files belong to the download manager

Retain a thread-safe operation-owned ledger of **selected, actually used** original
descriptors: origin, address, revision/hash and final local target. Keep this distinct
from the wider set that remote Prepare happened to inspect. Include parents, BOMs,
relocation descriptors and metadata, even if absent from final selected solutions.

At `BasicPartEnricher` / `PartDownloadScope.downloadAll`, the download manager combines
that ledger with the parts requested by the existing enrichment experts. The backend
can then put POMs, metadata and JARs in the same bounded bulk calls. Enrichment experts
retain full control over requested parts. Materialization obligations need not appear
as visible parts in the analysis graph. Alias-specific metadata destinations differ
from conventional part paths and must not be forced into a versioned-part-only API.

The existing `BulkPartResolver` / `CachePartTransfer` path is the basis, but metadata
obligations need a generic target/address representation. Use the chosen origin rather
than reselecting another repository for a previously used model. Unresolved normal
payload requests retain the existing ordinary downloader fallback.

No eager connection/file locks: capture acquires its target lock, verifies/discards
competing writes and atomically publishes verified original bytes. Deduplicate by
origin plus canonical target/revision; conflicting revisions are errors. Respect the
existing five-request bound, retry policy and download events. A failed required
materialization makes completion incomplete; it must not pretend to have an offline-
complete cache. Never regenerate XML from the declared model.

## Completion cannot depend solely on enrichment

Classpath walks without requested enrichment, plain transitive walks and direct
declared-artifact clients also exist. The current classpath resolver skips enrichment
entirely when no enrichment flags/context are present. Therefore:

1. Default legacy/direct calls keep eager file behavior.
2. Defer only within an operation whose orchestrator guarantees completion.
3. That completion drains the ledger before successful return, also for zero payload
   requests. Early `FileResource` consumers must force materialization before opening
   the path; returning a promised file as an already existing file is not acceptable.
4. Cancellation/failure may leave verified finished files, never partial final targets.

The standard classpath orchestrator can enable this automatically once it owns that
completion guarantee. A new application-specific walker is unnecessary. Expose an
explicit advanced option only if callers deliberately want models without an offline
file-cache guarantee; do not silently change the old API contract.

## Protocol and cache correctness

Use optional requested capabilities so older clients/servers retain eager descriptor
bulks. Pin each model to its original descriptor hash/revision. Reuploads, deletes and
scope changes invalidate the appropriate bindings; model presence alone is not proof
of repository authorization or freshness. Avoid transferring Resource/ResourceSource
objects or executable/lazy server suppliers. The existing Prepare cloning filter only
allows coordinate properties on artifact identities: it would strip declared-artifact
and dependency fields if reused unchanged. Give the new descriptor DTOs deliberate
cloning rules while keeping unrelated Reason graphs bounded.

## Required validation before making it the default

- Exact same compiled graph, range choices, parent/import/relocation behavior and
  selected origins as the eager path, including mixed local and ordinary remote repos.
- Byte-identical original POMs, metadata and payloads after successful completion;
  offline repeat and known FileResource/linker consumers still work.
- No enrichment, empty payload list, graph failure, cancellation, shared workers,
  hash mismatch, changed revision, conflicting target and legacy implementation tests.
- New client timing boundaries: Prepare/model decode, local model walk, deferred
  materialization/payload. Do not add parallel per-request durations as wall time.
- Repeat five paired shaped-link measurements. Under-one-second resolution remains
  a goal, not a result established by this investigation.
