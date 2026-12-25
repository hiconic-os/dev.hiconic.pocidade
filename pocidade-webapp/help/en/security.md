<!-- help: security; revision: 1 -->
# Access rules

## Rule evaluation {#evaluation}

Only the rules explicitly configured on this repository are evaluated, top to bottom. The last matching rule decides; neither deny nor specificity has automatic priority. Without a match, access is denied. Drag rules or use Up and Down.

Users with a configured administration role can always repair these settings. Content access and operations still require matching repository rules.

## Audience {#audience}

A rule may name several roles; matching any role is sufficient. Everyone also includes anonymous callers and can enable public browsing or downloads. Keep technical role identifiers unchanged when changing the interface language.

## Actions {#actions}

Select the allowed or denied operations together with the content selector. Reading and publishing have distinct permissions. A public Maven endpoint does not grant access to the administration UI. Details of denied requests appear as modeled Reasons.

Rule groups run in order, including nested groups and references. A nonmatching rule abstains. A matching terminal rule stops the entire evaluation. Content conditions use the shared selection language with direct coordinate and part comparisons; `latest` and `requiredByViews` are unavailable here. The access probe explains decisions before saving.

Delegated reading requires both source consent for the specific consumer and opt-in at the composite delegate or view base. It applies only to browsing and downloads; publish, delete and management permissions are never bypassed. Consent does not propagate automatically through additional delegates.

**Library and composition:** No matching rule means access is denied. Shared groups apply only where explicitly referenced. An empty repository scope means availability everywhere, not automatic application. Adding a rule opens one dialog with a page stack and breadcrumb. Its pivot directly offers new single rules, new groups, examples and saved definitions together. Saved definitions insert references; examples insert independent copies. New rules and groups initially remain local drafts. A group can reopen the same pivot in the same modal. Back and breadcrumb discard only the abandoned drafts after confirmation, preserving the parent page state. Only Save copy in library creates a reusable entry; the local rule stays independent. Allow everything also permits anonymous publishing, deletion and management, without stopping evaluation.

The open group is already the page context and is not shown again as a root node. This also applies to repository access rules. The list starts directly with its members. Add rule always targets the open group, independently of selection. To add inside a subgroup, first open that subgroup for editing.

---

### Related topics

[Content filters](filters.md) · [Repositories](repositories.md) · [Troubleshooting](diagnostics.md)

Roles are selected from the active platform role catalog. The dialog offers search and paging; the server checks catalog bindings again when saving. Manual entry is an explicit exception: read the warning and acknowledge that the name is unverified and may grant access when the role is introduced later. No platform role is created. Manual badges remain marked; reselecting a known role verifies it. A removed catalog role is shown as unknown rather than silently removed. Existing free-form assignments are migrated once as manual. This is name-based validation across independent stores, not a database foreign key or automatic role renaming.
