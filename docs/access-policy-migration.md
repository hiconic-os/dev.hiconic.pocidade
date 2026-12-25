# Access policy storage and migration

The upgrade is additive. Existing repository identities, artifact identities, resource sources,
credentials and payload bytes are retained. A fresh schema is not required.

## Upgrade sequence

1. Back up the database before installing the new application. Keep the matching application
   image, DB backup and resource-storage configuration together as a rollback point.
2. Install the additive model schema before allowing application traffic. The schema update also
   fills SQL NULLs in the new delegate and view-base `useDelegatedAccess` columns with `false`
   before Hibernate can load existing rows. Explicit consent values remain unchanged. Do not mix old and new
   application versions for writes: old applications do not understand the new policy root.
3. Startup converts legacy rule lists under the existing distributed database mutation lock.
   Former global rules are copied into a named library group and explicitly referenced before
   the existing policy of each repository present during migration. Order and terminal behavior
   remain intact. Repository/artifact IDs, credentials and payloads are preserved.
4. The former global policy is cleared in the same transaction. The internal RepositorySecurity
   row remains only as the library revision/invalidation epoch. Repeating startup does not add
   more references or restore deleted grants. Newly created repositories never inherit this group.
5. Existing regex selectors retain their exact full-match meaning. They can be replaced explicitly
   with shared-language conditions. No database reset or additional schema column is required.

## Configuration recovery

Roles explicitly listed in `repositoryConfigurationAdminRoles` may always read and repair
repository configuration, including its access policy, credentials and reusable policy definitions.
This check precedes policy/delegation compilation so a broken graph cannot lock out its repair.
It does not bypass browsing, downloads, uploads, artifact deletion, upstream deletion or operation
permissions. A sync/import still needs the ordinary repository management permission; deletion
also needs delete permission. Administrative configuration mutations are audited without secrets.
The default recovery set is `repo-admin`; the local/prod examples explicitly add `admin`. RX
platform administrator roles are not implicitly added. Empty recovery sets fail startup.
The old `initialRepositoryAdminRoles` setting is ignored; it no longer bootstraps content grants.
The retired Get/UpdateRepositorySecurity API returns UnsupportedOperation.

Rollback after new policies have been edited requires the DB backup: old applications cannot
represent nested policies or terminal decisions. Do not roll back only the application image.
The old rule model is retained for reading unconverted data; it is not the active editing model.
Removing its obsolete tables is a separate schema migration after backup and verification.

Condition source, bound condition documents and long policy descriptions use explicit CLOB
mappings rather than short SQL string columns.

## Ownership and references

Embedded rule and sequence nodes belong to their policy root. Replacing a root deletes its old
owned tree. Named references use stable policy IDs; copying a tree retains those references.
Named policy keys are unique within their repository scope (or the global scope), checked under
the common writer lock. Referenced policies cannot be deleted. A repository with repository-local
policies cannot be deleted until those policies have been removed.

Delegated-read consent uses stable consumer repository IDs. Deleting and recreating a repository
with the same name does not transfer consent. Consent applies independently at each edge, and
only to browse/download. Publish, delete and manage always require the caller's normal rights.

## Authorization cost

The repository graph loader owns a bounded cache of compiled, role-independent policy snapshots.
A snapshot resolves references, parses conditions and compiles patterns once. It does not retain
a persistence session or load resource payloads. Normal checks scan compiled instructions with
the current caller roles and address; they do not issue DB queries or parse expressions.

Keys include repository identity, repository revision, persisted policy-library revision and
local invalidation epoch. Shared policy changes, or changes to selection rules used by policies,
bump the persisted security revision in the same transaction. Existing cluster configuration
notifications invalidate the compiled snapshots and read-scope proofs. Actor-specific permissions
are not cached independently of these revisions.

The permission probe is an administration tool. It renders ordered decisions, abstentions,
overrides and terminal stops. A repository permission alone does not establish that a requested
artifact exists or passes view/responsibility constraints.

## Verification

AccessPolicyMigrationTest compares old and new permission decisions after actual persistence,
checks unchanged repository/artifact IDs and confirms repeated migration preserves revisions.
AccessPolicyEvaluatorTest covers cascade order, terminal decisions, cycles, legacy selectors and
cache reuse across roles, including repeated checks without a persistence session.
RepositoryDelegationTest covers two-sided consent, administrative exclusions and nested paths.
AccessPolicyCatalogTest covers shared edits, optimistic revisions, reference cycles and deletion.

## Role catalog and explicit manual names

AccessRule.manualRoles is an additive string-set mapping, not a new primitive column. Startup
marks existing free-form AccessRule roles as manual once under the cluster mutation lock and
persists a role-bindings-v1 migration marker. No payloads or role definitions are changed. This
preserves legacy intent without pretending it was verified. Subsequent catalog removals do not
convert verified bindings to manual. Normal role bindings are checked on saves (including shared
references); an explicit manual subset can be saved even if the directory is unsupported. Runtime
authorization still matches role names and never queries the directory. This is not a foreign key
across the authentication and repository databases; renames/deletions are not automatically repaired.
