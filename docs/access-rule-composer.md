# Access-rule composer

The selection pivot contains new local rule/group actions and one list combining examples and
saved definitions. Saved definitions are referenced; examples are cloned. New values remain
local to their parent draft. Saving a copy in the library is explicit and does not replace the
local value with a reference.

`StackDialog` owns one native dialog and persistent, typed page frames. Recursive selection,
rule editing, group editing, library editing and content-rule selection push frames into this
same owner. Hidden parent frames retain draft, selection, focus target and scroll state.
Breadcrumb/Back/Escape discard only departed frames, after an inline confirmation if needed.
An in-flight library write prevents navigation until its outcome is known. Acceptance assigns
the child draft before removing its frame; cancellation never assigns it.

This follows the actual Hiconic Explorer's `ResolverFrame`/`ValueResolverDialog` navigation and
creation rollback, inspected in:
https://github.com/hiconic-os/dev.hiconic.hiconic-explorer/blob/main/terminals/explorer-terminal/src/app.tsx
The policy UI uses immutable value drafts rather than the Explorer's nested session transactions.
Explicit library saves remain persisted even if the surrounding local composition is cancelled.

Only the repository root and its explicit references are evaluated. A library definition with no
repository scope is reusable everywhere, but never applies automatically. Platform configuration
administration is a separate recovery privilege, not a rule or a content permission.

The open group (including repository access configuration) is implicit: the list starts with
its children, not a synthetic root row. Adding always targets that open group. A subgroup is
opened as its own step to add members inside it. The group name remains in the page controls.

Audience roles use structured name arrays and individually removable badges. Add role pushes a
searchable, paginated RolePicker on the SAME dialog stack. Catalog bindings are rechecked on the
server. Manual entry has a separate tab, explains future exact-name activation and creates no role;
explicit acknowledgment is required before assigning the name. AccessRule.manualRoles persists the
per-name opt-out (a subset of roles), rather than making it a transient UI-only checkbox. Manual
bindings remain marked until a deliberate catalog selection verifies them. Missing known roles are
shown as unknown; provider failures are not treated as an empty authoritative catalog.

The active RX UserService supplies role identity projections, including group role names. Static
configuration and access-based implementations are supported; unsupported providers fail explicitly.
The name-based authorization contract stays unchanged: no cross-access DB foreign key, automatic
rename or per-download role-directory query. Verification is administrative and happens at save.
Legacy free-form bindings are marked manual once under the distributed migration lock; later
catalog deletions are never automatically converted into manual decisions.

repositoryConfigurationAdminRoles explicitly selects configuration recovery roles (default:
repo-admin). Local and production example configurations choose admin + repo-admin. Platform
administrator roles are not implicitly added. Empty recovery sets are rejected at startup.
