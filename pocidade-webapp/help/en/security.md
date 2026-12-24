<!-- help: security; revision: 1 -->
# Access rules

## Rule evaluation {#evaluation}

Rules run top to bottom: global rules first, then repository rules. The last matching rule decides; neither deny nor specificity has automatic priority. Without a matching rule, access is denied. Drag rules or use Up and Down.

## Audience {#audience}

A rule may name several roles; matching any role is sufficient. Everyone also includes anonymous callers and can enable public browsing or downloads. Keep technical role identifiers unchanged when changing the interface language.

## Actions {#actions}

Select the allowed or denied operations together with the content selector. Reading and publishing have distinct permissions. A public Maven endpoint does not grant access to the administration UI. Details of denied requests appear as modeled Reasons.

Sequences run in order, including nested sequences and references. A nonmatching rule makes no decision. The last matching rule wins, unless a matching terminal rule stops the entire evaluation, including later global and repository rules. Named policies can be referenced or copied; copies retain any references inside them. Templates are editable starting points, not synchronized master records. Content conditions use the shared selection language, including direct coordinate and part comparisons. Aggregate conditions such as `latest` and `requiredByViews` are unavailable for access checks. Use the access probe to inspect decisions before saving.

Delegated reading requires both source consent for the specific consumer and opt-in at the composite delegate or view base. It applies only to browsing and downloads; publish, delete and management permissions are never bypassed. Consent does not propagate automatically through additional delegates.

---

### Related topics

[Content filters](filters.md) · [Repositories](repositories.md) · [Troubleshooting](diagnostics.md)
