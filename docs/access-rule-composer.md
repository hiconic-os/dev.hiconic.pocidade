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

Audience roles are individually removable tokens with a contrasting add action. Enter commits,
Escape cancels only the token entry, duplicates collapse, and commas are rejected per token.
Everyone retains the selected tokens while disabling edits. No authoritative role-directory API is
available here; token entry does not imply referential validation. Names remain compatible with
roles supplied by platform authentication. Repository rules run in their explicit order; the last match wins unless a terminal rule stops
the whole cascade. There is no implicit global stage.
