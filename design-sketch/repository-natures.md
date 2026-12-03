# Stable Repository identity and replaceable RepositoryNature

New repositories are concrete `Repository` entities. Name, id, rules, description and optimistic revision belong to this stable identity. The owned `nature` carries configuration and selects repository behavior:

- `NativeNature` and `ProxyNature` derive from `StoredNature` (content constraint, sealed metadata and change-source configuration).
- `ProxyNature` additionally has the upstream URL and optional external credential profile. Managed confidential credentials remain keyed by the stable repository name.
- `CompositeNature` has ordered delegate edges.
- `ViewNature` has a base Repository, view dependencies, bindings, quality expectation and refresh policy.

Artifacts, named files, delegate edges and view bases refer to Repository, never to its nature. New writes clone the owned configuration into the persistence session. Replacing a nature replaces its configuration graph and increments the repository revision; it does not recreate the repository or move its content. Nature ownership is unique. Expert selection, graph traversal, metadata projection, change sources, proxy transport, credentials and UI use nature as the authority, even when a historical record retains a legacy Java identity subtype.

## Historical data

The old NativeRepository/ProxyRepository/VirtualRepository/CompositeRepository/ViewRepository identity types and their fields remain deprecated migration contracts. New API creates use Repository. A read-only compatibility interpretation supports unmigrated records and old input fixtures; a present nature always wins.

The production request processor upgrades legacy rows once, on its first repository request after access deployment. `RepositoryAdministration.migrateLegacyNatures()` performs one transaction: create owned natures, copy configuration, resolve references to the existing identities, clear old configuration fields, and advance revisions. Repository, Artifact, Part and ResourceSource identities remain intact. Running the upgrade again has no effect. Failure is retried by the processor rather than marked complete. Existing cursors/scopes rebase because configuration revisions/type fingerprints change.

This is an additive model/schema transition followed by a configuration-data migration. Keep a stopped-app H2 snapshot before applying it to a populated local database. The legacy entity discriminators remain in place; there is no mass content-FK rewrite or entity retyping.

## Controlled changes

Normal update retains name/id and checks the expected revision. Graph cycles and incompatible content constraints remain rejected. A nature change cannot abandon locally owned content by switching to a non-storage nature.

Removing a proxy upstream through ordinary UpdateRepository is intentionally not available: it will require a verified completed migration. Populated native repositories can become proxies: their existing content and artifacts are explicitly claimed as local before the nature changes, preserving identity and local metadata contributions. Configuration replacements of an existing proxy retain its cached content and incoming references.

A fetch verifies that its proxy nature/configuration is still current before committing bytes or a 304 validation. Late results from a previous configuration cannot populate a reconfigured repository. A concurrently created immutable local part is retained rather than overwritten by an in-flight fetch.

## Next stages

This change establishes the identity/configuration axis and preserves existing read behavior. Publishing and mixed proxy/native metadata are now implemented in the subsequent publishing stage; see repository-publishing.md. Durable resumable proxy sync is implemented in repository-sync.md; verified final nativization remains future work.

The intended next design remains: proxies accept local publishing; track local responsibility versus upstream/cache provenance; compose their effective overview; run a persisted, resumable sync independently as prefill; then verify the final upstream index and remove ProxyNature in a controlled migration transaction. A native Nature must receive the shared storage policy while the completed migration retains source/audit history. The ordinary update API must not bypass that proof.

## Verified local upgrade

89 Java tests and 49 UI tests pass. The existing local H2 database was snapshotted while stopped to `runtime/pocidade-local/db/repository.before-natures-20261120.mv.db`. All ten repository identities were compared via API before/after and retained their IDs; every row now has a persisted nature. Public native/release/development JAR access, normal native mc Wire/classpath resolution against the release view, native parallel bulk transport and direct Web-RPC captures pass. The actual admin UI restores the migrated view configuration and inspects protection references without browser errors. The local app remains running on port 8097.

Durable resumable proxy prefill is now implemented; see [repository-sync.md](repository-sync.md). Removing the upstream still requires the separate convergence proof and verified nativization step.
