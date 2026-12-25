<!-- help: operations; revision: 12 -->
# Repository operations

## Synchronization {#sync}

Synchronization requires upstream artifact and part reflection. It imports the selected versions and verifies payloads with inventory or HTTP hashes, falling back to a checksum sidecar. Checksum files are served virtually; signatures remain real parts. At most five parts transfer concurrently. GitHub inventories use checkpointed GraphQL pages with visible page and version counts.

## Takeover {#takeover}

Move publishers to Pocidade and stop upstream publication before takeover. Full reflection and final verification are required; restricted synchronization is not sufficient. The repository becomes native while retaining its name, URL, permissions and content. An incompatible synchronization schedule is disabled.

## Operation control {#control}

Open an operation from the repository list or the global Operations monitor. Its own workspace tab shows immutable input, Activity, Selection and Diagnostics. The phase journal contains counts, progress, results and modeled failure causes. Pause preserves checkpoints; cancel stops further work and drains required payload cleanup. Interrupted running work resumes through database leases after restart, including across replicas. Use New run with these inputs to start a separate editable execution. Removing history never removes repository contents.

A stopped running operation continues its existing phase from checkpoints. Its frozen selection, discovered part lists and verified transfers remain; saved GitHub inventory pages may be restored locally without another remote inventory scan. Before continuation lists earlier sections of this same operation, not separate jobs. Manually paused work stays paused. Run again opens a new editable execution with the same inputs. On narrow windows, switch between inputs and progress.

## Rule-based deletion {#delete}

Deletion works on local native or proxy storage, never by implicitly deleting composite delegates or view bases. Start deletion first determines a paginated selection and waits for Confirm deletion. Every selected version and part needs permission. Changed selected content stops execution; newly published versions are outside the frozen selection. Logical records are removed in batches, then unreferenced payloads are released. Shared payloads remain. Proxy content may be fetched again later. Scheduled deletion is explicitly enabled automation and does not wait for interactive confirmation.

The frozen selection is a compact table with a filter and infinite paging. An artifact link opens its normal detail tab. The question-mark action opens the inclusion evidence in a separate dialog, with the frozen rule available there; evidence does not expand every table row. Inspecting, filtering or paging never recalculates the deletion selection.


Upstream cleanup has its own tab on a proxy repository. It deletes versions in the remote repository, leaving the local proxy cache intact. Configure separate administrative credentials there; read credentials are never reused for deletion. The caller also needs `deleteUpstream` permission for each selected version. A rule selects what to DELETE, so express protection as exclusions, for example `groupId is "com.example" and not latest("#.#~")`. The current artifact-index family is always excluded.

A manual run freezes the upstream selection and waits for confirmation. Resuming retains that selection. GitHub uses its full GraphQL inventory and stable REST version identifiers. Pocidade delegates bounded exact selections to idempotent remote deletion operations. Generic Maven requires a declared complete artifact-index and support for HTTP DELETE on a version directory; metadata writes require strong ETags and conditional updates. Unsupported capabilities fail rather than guessing another destructive operation.

Metadata maintenance is grouped by artifact. GitHub and Pocidade maintain their Maven metadata themselves; generic Maven version lists and checksum sidecars are updated explicitly. A configured artifact-index receives deletion entries. Pending repairs are checkpointed and prevent history removal or another repository operation until resumed successfully. Cancellation stops selecting further work and completes required repair; pause or shutdown preserves it for continuation. Local deletion and upstream cleanup have separate schedules; automatic runs need no interactive confirmation.

## Workspace organization {#workspace}

Repositories opens the Maven repository overview. Manage opens an independent main tab for each repository, with Configuration, Access rules, Synchronization and Deletion. The operation sections contain the selected rule, schedule settings and associated execution list. Execute sync or Execute deletion opens the concrete run page and begins immediately; manual deletion still waits for confirmation after selection. One-off execution opens the same page as an editable input stage without changing saved defaults. An empty rule selects all matching contents. The global Operations entry lists runs and links to their pages. Maven and NPM have distinct navigation sections; there is no separate Overview page.

## Time plans and history {#schedule}

A rule chooses content; a schedule chooses when; an operation records one execution. Schedule settings supports intervals, daily times and selected weekdays, with an IANA time zone such as Europe/Berlin. Enabling scheduling activates automation; disabling it retains settings. A missed series produces at most one catch-up run. Unfinished repository work postpones a new run. Calendar schedules handle daylight-saving changes and run once on overlap days. Schedule claims and job creation commit together across replicas. Saving a schedule delegates the caller’s repository roles; current content permissions are checked during execution.

Manual runs remain until explicitly removed. Automatic runs copy their success, failure and cancellation retention days when created, defaulting to 30, 90 and 30 days. Their expiry starts at completion and later schedule edits are not retroactive. Keep history exempts a run from expiry. Active, paused or unfinished payload cleanup is never automatically removed. History cleanup is batched; it removes records and checkpoints, not artifact data.

[Rules](selection-rules.md) · [Parts](parts.md)


For local deletion in a native Maven repository, Schedule settings can also select a saved cleanup policy for that repository. The selection rule chooses candidates; the policy protects latest versions, release markers and configured views. Execute deletion uses both saved settings, while One-off deletion starts independently. Each scheduled occurrence freezes the current policy and evaluates its protection sources freshly, without interactive confirmation. A missing policy or unresolved required view stops cleanup rather than dropping protection. Referenced policies cannot be deleted or moved to another target until removed from the schedule; existing runs retain their own snapshots. A broken schedule can still be disabled.

## Dependency import {#dependency-import}

Choose a source repository (a composite is supported), a storage-enabled target and terminal coordinates. Remote sources have upstream access without local storage; new Remote repositories are administrator-only until explicitly authorized. The import uses a fixed download walk like Jinni, with no classpath clash reduction. By default runtime includes compile and runtime dependencies, excluding optional dependencies. The compile badge additionally includes provided; test includes compile and test. Selected scopes combine. Parents, imported BOMs and relocations remain included. This avoids the unbounded traversal of unrelated test and optional integrations. Part reflection retains conventional and literal files; an empty part specification discovers all available parts.

The operation resolves once, saves a compressed modeled analysis and freezes concrete versions, POM hashes and its part manifest. The Dependency analysis browser has Terminals, Solutions, Licenses and Part identifications in that order. Clashes, Unresolved and Incomplete appear only when nonempty. License/part usage opens an artifact-root tab; artifact links show the source before completion and the target afterwards. Category badges and entry filters narrow the display. Activity keeps the independent progress log.

Before confirmation, artifact checkboxes and Exclude subtree reduce the import. The subtree action includes dependency, parent and import links; shared dependencies may therefore also be excluded. A warning remains visible: exclusion does not promise a complete remaining dependency graph. In Part identifications, uncheck a type such as :jar.sigstore.json to omit it for all artifacts. POMs stay included for selected artifacts. Reset selection restores everything. Changes save immediately on the server with a revision check, without rerunning ranges. Confirmation freezes the selection. Target badges show already present files out of planned files, as observed during preparation; target presence is checked again during transfer.

Licenses distinguish permissive, copyleft, restricted, proprietary, unknown and missing declarations. Nearest inherited POM declarations retain their origin. Multiple licenses do not imply AND or OR. The license expectation requests review, open source or permissive licenses; unknown or conflicting declarations require acknowledgment, not permanent rejection. These categories assist review and are not legal approval. Missing dependencies or files keep reachable results and Reasons. Existing files skip transfer; conflicting known hashes and corrupted downloads remain errors. Up to five parts transfer concurrently with hash verification. Pause/resume preserves completed files, concrete versions and selection. History removal deletes owned analysis resources and manifests, never imported artifacts.


Transfer diagnostics are available in the operation Diagnostics tab: aggregate timings, HTTP statuses and checksum sources instead of individual log entries. Parallel and nested times overlap. Empty upstream versions remain visible as selection warnings; prefill continues, while takeover remains blocked until they are resolved.
