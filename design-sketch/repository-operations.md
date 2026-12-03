# Durable repository operations

RepositorySyncJob is the compatible persisted contract for Sync and Übernahme (RepositoryOperationKind.sync/takeover). Existing Sync API names remain valid. StartRepositoryTakeover adds the takeover entry point; CancelRepositorySync controls either kind. All requests are RepositoryAdminRequests, inherit role authorization, and expose Web API mappings. Start/resume/pause/cancel check repository management policy. No bearer credentials are persisted; worker reads reevaluate repository policies using the durable operation grant and current upstream credential configuration.

## Execution and control

RepositoryOperationIntent separates running/paused/cancelled intent from observed status. queued/discovering/syncing/verifying describe active work; interrupted represents shutdown/lost worker; failed requires explicit repair/resume; paused is a user pause; cancelled/completed are terminal. Historical paused jobs without intent are never automatically resumed.

The module deploys a platform Worker at application-ready time, after legacy nature migration, and stops it explicitly onApplicationShutdown as well as during managed-bean destruction. Each replica can dispatch; operation singletons are established by database-coordinated claims rather than relying on JVM-local singleton leadership. DbLocking uses the same configured database as repository data, with a shared mutation-lock identifier based on accessId. Administration, publication, proxy cache writes and operation control share this lock. Configurations representing replicas must use the same database/accessId, shared resource storage, and unique platform node identities.

Each queued/running attempt owns an unpredictable persisted token and a 90-second lease. Renewal runs every two seconds and interrupts local work when another replica requests pause/cancel or ownership is lost. Only one active operation can be admitted/resumed per repository, including operations currently draining a pause/cancel. Replica-local execution is bounded to two jobs; different repositories can execute on different replicas. Current ownership/lease and configuration are checked before checkpoint/finalization changes under the shared DB mutation lock. Privileged arbitrary writes through the raw Access are not a supported operation-control API; do not assume that annotating a GM property with @Version transports an old PersistenceGmSession version through this Access.

Shutdown stops dispatch/renewal, interrupts I/O and checkpoints remaining local ownership as interrupted without changing running intent. It waits up to ten seconds for local execution and up to five seconds to acquire the cleanup mutation lock; if cleanup cannot run, the persisted lease remains the recovery boundary. Another replica or the next JVM automatically acquires interrupted/expired running work. Browser lifetime and routing do not own execution. File writes are verified and idempotent, so a request interrupted before checkpointing may be repeated. User pause and terminal cancellation do not restart. Failure does not trigger an unbounded retry loop.

## Verified takeover

Publishers must first be switched to Pocidade. StartRepositoryTakeover requires upstreamWritesStopped=true: an explicit confirmation that no producer still publishes upstream. The repository remains a writable proxy throughout synchronization/verification. There is no publish-complete protocol or assumption that the repository server can freeze GitHub writers.

1. Discover a complete artifact inventory; partial sources fail before copying. Enforce the repository content constraint.
2. Discover complete file inventories and synchronize files, including non-conventional files and metadata. Verify every reflected checksum assertion. Existing valid immutable/local content is retained. Force mutable metadata revalidation, including sealed proxies.
3. Read the artifact inventory again, inspect current file sets, and reread the artifact inventory after file inspection. Add newly found artifacts/files and repeat copy/verification as necessary. A changed inventory refreshes deduplicated G/GA/GAV metadata. Checkpoints and counters remain durable across passes. At most five verification passes are allowed before requiring operator intervention.
4. Under the shared mutation lock, recheck ownership, configuration, management rights, completeness and completed checkpoints. Create NativeNature, transfer the owned content constraint and sealed configuration, retain Repository identity/content/rules, increment repository revision, remove obsolete proxy nature/change source and owned upstream credentials, and persist completed operation state in the same Access transaction.

Pocidade cursors are opaque randomized encrypted values, not stable content revisions. The sync hashes the ordered visible change stream (including metadata events) for its comparison revision; it does not compare encrypted cursors or unrelated repository activity. GitHub artifact-index uses its exact snapshot digest. Upstream-freeze confirmation remains necessary for the final cross-server cutover boundary. This operation does not delete historical cached/local content.

## UI

Repository operations has its own workspace tab, with repository filtering, paged history, a stable master/detail layout and independent scrolling. Polling updates progress without replacing selection. Repository synchronization sections link to the global tab and can start Sync or Übernahme. The takeover action presents the upstream-publishing acknowledgement before sending the request. Pause, resume and cancel use modeled requests; interruption/failure/completeness/verification phases are visible. Only generated output metadata/checksums change representation; ordinary local publications remain authoritative.

Views and artifact cleanup are separate subsequent work.

## Platform lifecycle corrections and verification (2026-11-21)

The real JVM-restart exercise exposed two platform defects now fixed in hiconic.platform.reflex:
- RxExecutionSpace.defaultWorkerManager must be @Managed. Otherwise startDefaultWorkerManagerIfRelevant compares a newly constructed manager with the holder's different manager and never starts queued default workers. A regression test asserts immediate worker deployment after application ready.
- RxPlatform's JVM shutdown hook must call platform.close() itself. Merely notifying the main thread lets the JVM terminate before main-thread cleanup/checkpointing finishes. The hook now waits for cleanup, wakes main in finally, and close is synchronized/idempotent for hook/main concurrency. Two platform tests cover in-hook cleanup ordering and wakeup even on failure.

Local H2 URLs use DB_CLOSE_ON_EXIT=FALSE, so H2 does not independently close the database before platform cleanup. The database still closes normally through the managed connection pool. Relative canonicalPath-based locations remain unchanged.

Verified:136 Pocidade Java tests,2 focused platform shutdown tests,51 Playwright tests, plus a real local operations UI without browser errors. RepositoryTakeoverSmoke uses a real HTTP fixture, authenticated Web-RPC and the real persisted local H2 app. It blocks a JAR, stops/restarts the JVM, observes a new request before any resume/request trigger, releases the body, verifies completion, takes over the repository, stops upstream and reads cached content. It then creates a Pocidade API proxy of that native repository and verifies a second takeover with inline virtual checksum assertions. Both takeovers converge in one verification pass. Case b exercised lease-expiration fallback; final case d, with both platform fixes and H2 configuration, resumed directly after startup (marker created about nine seconds after the restart request, before the90-second lease boundary).

Final fixture repositories:demo-takeover-35ee1e35 and demo-takeover-35ee1e35-pocidade. Sync:a79897a4-8a26-4d2f-9ef9-a122b63e3457; first takeover:8101ac46-1230-48fe-b33b-d06b9a3eed92. Older successful fixtures from cases b/c are also retained. The deliberately abandoned first fixture job6c9b26c0-6af9-45e7-8464-282226d2740c was cancelled through the modeled REST API (POST a JSON CancelRepositorySync body). No real GitHub repository was taken over. Initial H2 backup:runtime/pocidade-local/db/repository.before-operations-takeover-20261121.mv.db. No commits or pushes performed.

## Scheduled local retention protection (2026-11-30)

`RepositoryOperationSchedule.cleanupPolicyName` optionally adds a saved policy to
local deletion of a native Maven repository. It is not valid for sync, proxy-local
deletion or upstream cleanup. Candidate selection and protection remain separate:
the reusable selection rule narrows candidates, then the cleanup policy excludes
latest/release/view-protected versions. A policy does not widen the selection.

The scheduler submits the same `PlanRepositoryDeletion` used for manual cleanup.
Its existing automatic-run contract bypasses confirmation only after freezing the
selection/protection inputs. Each occurrence captures the current policy; later
policy edits do not mutate earlier jobs. Required views are freshly resolved and
current permission/configuration/journal fences remain checked before deletion.
Missing or unresolvable protection fails closed. Next-run claims and operation
creation remain atomic and coalesced across replicas.

Policy references are checked under the same mutation lock as policy changes.
Referenced policies, including references from disabled schedules, cannot be deleted
or retargeted. Nature changes disable incompatible schedules. A damaged existing
reference does not prevent disabling that schedule; enabling or newly assigning a
reference validates the target and current policy again.

The UI exposes the policy in the schedule dialog and management toolbar. Immediate
execution carries the saved candidate rule and policy into a reviewed one-off run;
an independent one-off starts without those saved defaults. Available policies are
restricted to the current target. Loading failures retain the selected reference,
block enabling, and still permit disabling. Help and labels cover all eight languages.
