# Maven workflow closure — 2026-12-01

This is the current closure checklist, rather than another speculative feature plan.
Earlier design sketches contain historical “next stage” paragraphs that do not describe
the current implementation. Functionality is separated from deployment qualification.

## Present workflow foundation

- Maven GET/HEAD/conditional/range reads, typed inventories, PUT publication, checksum
  assertions and virtual sidecars use the central optionally authenticated API.
- Native/proxy/composite/view natures share authorization and artifact addressing.
  Local/upstream metadata contributions and view restrictions use the shared projection.
- MC remote resolution, compact descriptors, prefill and bulk enrichment have the
  retained functional tests and measured real-MC equivalence checks.
- Views compile through MC, apply restrictions to normal reads as well as remote walks,
  and support scope/freshness semantics rather than a resolver-specific shortcut.
- Sync/takeover/import/deletion use persisted ownership, checkpoints, interruption,
  revalidation and bounded history/workspace reclamation. Reviewed dependency imports
  retain their analysis and license review; deletion separates logical and payload work.
- Selection rules are reusable; a retention policy adds latest/marker/view protection
  to native cleanup. Large operational selections are paged, unlike the separately
  bounded synchronous preview.

These are implementation/test findings, not a claim of a production S3/cluster soak
or a completed real organization migration.

## Gap closed in this pass: protected automatic cleanup

One-off cleanup already froze a `CleanupPolicy`; schedules previously carried only
candidate rules. The new optional schedule reference closes this missing link through
the existing API/worker rather than introducing another job type.

Acceptance checks:

1. Only local native Maven deletion may select a matching saved retention policy.
2. Automatic execution has no confirmation pause and protects latest versions,
   release markers and freshly compiled repository views.
3. Each occurrence freezes the current policy; an older job's snapshot remains intact
   after a policy change. Candidate rules and protection combine by intersection.
4. Missing policies/unavailable required views never cause unrestricted deletion.
5. Referenced policies cannot disappear or change target through normal administration.
   An already damaged schedule can still be disabled without discarding its reference.
6. The existing lease/single-occurrence mechanism remains in charge; UI immediate
   execution carries both settings, while independent one-offs remain independent.
7. Async option loading cannot reset the displayed saved policy. Loading failures
   preserve it and prevent activating unverified automation.

The tests use isolated H2/ResourceStorage and local browser fixtures. No real upstream
content is deleted and no schedule is enabled in the user's demo database by these tests.

## Explicitly outside this closure

- NPM functionality is not part of this Maven increment.
- Timestamped-SNAPSHOT view-definition scenarios were not established by the current
  release/dev fixtures. Different bytes at a non-unique SNAPSHOT address remain an
  explicit unsupported publishing behavior, not an accidentally promised overwrite.
- Provider inventory and a single very large artifact family can still be materialized
  during planning; the implementation is not constant-memory for arbitrary catalogs.
- Real S3, multi-replica failure/recovery, backup/restore and long-running load remain
  deployment qualification. The optional bulk lookahead experiment remains disabled.
- A real upstream takeover/cleanup needs a separately chosen source, verified overview,
  administrative credentials and deliberate operator cutover. This pass runs no such
  destructive live action.

The next closure work should come from a concrete failed acceptance case or one of
these explicit boundaries, rather than another unmeasured optimization round.

## Rule-based protection includes its defining artifacts

`requiredByViews` already builds its selected set from both composed filters and
all compilation references, including definition artifacts, transitive views,
parent/BOM descriptor inputs and explicit locks. Roots do not need a mounted
ViewNature endpoint. The same matcher serves preview/import and persisted operational
selection. A negated view selection therefore preserves its definitions as well as
its selected content; outer boolean conditions still have their ordinary meaning.

Additional regression coverage explicitly exercises a release root with an inherited
parent, imported BOM, dependent release view and a locked library version, and a
rule-based deletion resumed by a new worker. The newer unprotected library version
is the only deletion candidate. This is separate from the artifact release-marker
flag; no new model/descriptor syntax is introduced for this existing set semantics.

## Validation for this closure

- Complete backend suite: 432 tests, zero failures/errors.
- Additional rule/view-self-protection regression run: 27 tests pass, including the
  two new unmounted-root/parent/BOM/restart cases added after the complete suite.
- Browser workflow regression: all 17 relevant cleanup/scheduling/sync/upstream
  scenarios pass across the main run and the targeted rerun. Two pre-existing
  assertions were updated to the established tab/menu UI; the new async select
  restoration bug was fixed in the component.
- UI build, typed contracts, all eight message catalogs and 120 help pages validate.

No actual upstream deletion or takeover was executed. No automatic schedule was
enabled in the local demo. The database is preserved with a stopped-app snapshot
before adopting the additive schedule field.
