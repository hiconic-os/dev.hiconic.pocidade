# Pocidade data model

Repository identity is independent of its nature. `Repository.nature` selects native, proxy, remote, composite or view behavior. Changing a proxy to native is a verified takeover operation; stored artifact identities and payloads are retained.

| Nature | Configuration |
|---|---|
| NativeNature | Stored content, resource/cache policy and repository rights; no manual responsibility or external change feed |
| ProxyNature | Upstream protocol/credentials, optional artifact responsibility rule, change feed and metadata sealing, plus local storage |
| RemoteNature | Upstream protocol/credentials, optional artifact responsibility rule and change capabilities; no local artifact storage |
| CompositeNature | Explicitly ordered RepositoryDelegate entries |
| ViewNature | Configured base repository, view dependencies, quality and refresh options; no repository induction |

A delegate defaults to `exclusive=true`. Exclusive delegates are tried in saved order; a visible artifact offer pins its versions and parts to that delegation subtree. Missing versions/parts are not supplemented elsewhere. Artifact absence allows fallback; transport errors remain errors. If none of the exclusive delegates supplies an artifact, merging delegates contribute together. Nested composites retain their own selection policy. GUI insertion only suggests an initial position; persisted order is authoritative.

`UpstreamNature.artifactFilter` describes responsibility, not storage restrictions or permission. `RuleArtifactFilter` stores shared-rule-language source plus a server-compiled expanded snapshot. Operational rule graphs remain in pocidade-rule-model, outside persistence. The coordinate-only profile permits comparisons, boolean composition and bounded rule references, rejecting latest/requiredByViews. Source and expanded text use CLOB mappings. Authorization is always independent. Native membership comes from content; cached proxy records alone are not a complete upstream catalog. Pocidade upstream protocol implies its cursor change API.

Views project filters over the configured base. Definition resolution bypasses projection filters while retaining authorization; serving applies the compiled view. A composite base can supply definitions and artifacts from different delegates. Views never introduce or reorder repository sources.

Artifact coordinates and part addresses are independent of mc model types. Conventional parts preserve classifier/type; named parts retain literal filenames, including Maven metadata. StoredContent refers to ResourceSource so storage backing can change independently. Checksums are derived parts. Operation plans and checkpoints retain resumable discovery/transfer/deletion state; their owned resources are removed when operation history is deleted.

The remaining historical Repository subtypes are internal development/test input helpers. New configuration uses Repository plus RepositoryNature. mc public contracts are unchanged by this Pocidade configuration redesign.
