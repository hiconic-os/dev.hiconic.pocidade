# Publishing to native and proxy repositories

`PublishRepositoryPart` is the central, optionally authorized service request. It accepts a repository name, a structured conventional/named part address and a transient Resource. Maven PUT is a transport adapter using the alternative Maven path property; exactly one address form is accepted. Metadata XML establishes its group/artifact/version scope because paths alone are ambiguous. The service checks publish permission before reading bytes and checks current configuration and policy again under the shared mutation lock before committing.

A proxy is a physical store with an additional upstream, not a read-only remote alias. Local publication writes only to Pocidade, never upstream. Composite and view repositories remain read overlays and are not publication targets. Existing native repositories can become proxies without moving content or changing identity. The transition explicitly claims their existing artifacts and parts as local before replacing the nature. Removing a proxy upstream still requires a future verified migration.

## Content and conflict rules

StoredContent.origin is local or upstream; legacy null origins are interpreted from repository nature. Artifact.locallyPublished records local responsibility independently of fetched proxy artifacts. Ordinary part addresses are immutable: identical SHA-256 content is idempotent, different bytes produce PublicationConflict (HTTP409). This also protects local publications from a late in-flight upstream fetch. Timestamped snapshots use distinct immutable filenames; overwriting a non-unique SNAPSHOT filename with different bytes is not supported.

Invalid metadata XML, unsafe coordinate entries and excessive metadata entry counts are rejected before changing stored content. Uploads stream into a bounded temporary file, calculate MD5/SHA-1/SHA-256/SHA-512, validate optional declared checksums/length, then use configured ResourceSource storage. MaxPublishPartBytes defaults to256MiB. PublicationTooLarge maps to413; invalid input/checksums to400. API and Maven responses return all four checksums. Maven PUT returns201 for a new stored address and200 for a repeat or metadata update. It does not add a proprietary completion operation.

Ordinary checksum sidecars are validated against the corresponding payload when present. If a sidecar arrives first, a later payload must agree with it. A checksum-only upload does not publish a new version. Metadata checksum PUT validates the checksum of the local metadata upload and requires the metadata to exist first; it does not store a sidecar that could become stale. GET serves a generated checksum of the merged metadata representation, which can differ from the raw upload.

## Metadata contributions

There remains exactly one RepositoryMetadata address row per repository/group/artifact/version. Its main payload is the upstream representation once fetched. An owned MetadataContribution retains the local metadata separately. A local-only row mirrors that contribution until an upstream representation arrives; the first fetch preserves local bytes before replacing the main representation. Upstream validators belong only to the upstream representation.

All endpoints, including unfiltered physical stores, use the common metadata projection. The projection combines local and upstream contributions plus locally published concrete artifact records. Cached proxy artifact records alone never resurrect versions removed from upstream metadata. Local plugin-prefix and snapshot mappings win ties within the same owner; delegate order still controls precedence between different repositories. Each local metadata PUT replaces that local contribution, rather than indefinitely accumulating old uploaded versions.

On upstream404, local metadata remains available and the obsolete upstream contribution is removed. Where only locally published POMs exist, the missing upstream metadata row is removed and the projection derives versions from those local artifact records. Other upstream failures remain failures;503 is not silently interpreted as disappearance. Generated checksums/ETags describe projected bytes. Local publication is journaled transactionally so cursor consumers see metadata changes.

The shared mutation lock and transactions provide the same single-instance write coordination as existing repository configuration, proxy commits and deletion. Background synchronization, resumable migration, cross-instance distributed write coordination and verified final nativization remain later work.
