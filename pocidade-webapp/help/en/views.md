<!-- help: views; revision: 1 -->
# Repository views

## View dependencies {#definition}

A view uses a base repository and dependencies on view artifacts. Completion proposes known view coordinates. Definitions resolve through the base without content filters, while access rights still apply. Choose explicit release, development or any quality rather than relying on names.

## Refresh {#refresh}

Dynamic view definitions are rechecked on a new resolution scope and through manual refresh. Unscoped clients use a fixed refresh window that requests do not extend. Refresh and inspect view shows resolved view artifacts and protection references for inspection.

## Current scope {#status}

Views constrain both exposed versions in metadata and direct artifact access, so ordinary Maven clients benefit too. Nested views and composites are allowed without cycles. Inspection references are groundwork for cleanup; they do not mean a scheduled cleanup feature is already available.

---

### Related topics

[Composite repositories](composite.md) · [Dependency resolution](resolver.md) · [Sync and takeover](operations.md)
