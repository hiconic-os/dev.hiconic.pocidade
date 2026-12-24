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
3. Startup converts legacy global and repository rule lists under the existing distributed
   database mutation lock. Conversion and revision increments commit in one transaction.
4. A non-null access-policy root marks conversion complete. Restarting or running the conversion
   again leaves the root, revision and existing artifact data unchanged.
5. Existing regex selectors retain their exact full-match meaning in migrated rules. They can be
   replaced explicitly with conditions written in the shared selection language.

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

Keys include repository identity, repository revision, persisted global security revision and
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
