<!-- help: security; revision: 1 -->
# Access rules

## Rule evaluation {#evaluation}

Rules run top to bottom: global rules first, then repository rules. The last matching rule decides; neither deny nor specificity has automatic priority. Without a matching rule, access is denied. Drag rules or use Up and Down.

## Audience {#audience}

A rule may name several roles; matching any role is sufficient. Everyone also includes anonymous callers and can enable public browsing or downloads. Keep technical role identifiers unchanged when changing the interface language.

## Actions {#actions}

Select the allowed or denied operations together with the content selector. Reading and publishing have distinct permissions. A public Maven endpoint does not grant access to the administration UI. Details of denied requests appear as modeled Reasons.

---

### Related topics

[Content filters](filters.md) · [Repositories](repositories.md) · [Troubleshooting](diagnostics.md)
