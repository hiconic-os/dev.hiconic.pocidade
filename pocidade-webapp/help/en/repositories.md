<!-- help: repositories; revision: 4 -->
# Repositories

## Repository types {#types}

Native repositories store their own files. Proxies also accept uploads and fetch missing files upstream. Composites delegate to ordered repositories. Views expose a restricted selection from a base repository. Delegation may nest, but cycles are rejected.

## Configuration {#configure}

Create a repository with a stable name, choose its kind and save. Configuration and access rules have separate tabs. Save repository remains outside the scrolling editor. Upstream credentials are managed separately and saved immediately.

**Use local file cache** stores payloads on each server replica independently of the storage backend. The setting belongs to the physical repository that owns the content; composites and views use that owner’s setting. Changes require Save repository. Cache capacity, location and simultaneous backend access are configured for the application. Cache misses are verified before publication; existing complete cache entries can survive a restart. Disabling the cache streams directly from storage within the same backend access budget.

The cache observes hits and misses in bounded, ageing in-memory statistics. First accesses are not cached. Repeatedly used content may be written synchronously while the download streams; no complete file is buffered first. Under pressure, a candidate must justify replacing the existing files, with a margin that preserves similarly useful content. Active downloads and reserved writes count toward the budget. Without room, or on a cache write failure, delivery continues from storage. Range misses remain range requests.

## Delete {#delete}

Deletion requires an empty repository with no repository references. A refusal is shown as a notification with a detailed Reason in the activity log. Automated retention and cleanup scheduling are not provided by this screen.

Create a repository from the action in the Repositories tab. **Manage** opens configuration, access rules and synchronization. The save status covers configuration and access rules; saved credentials and the synchronization rule are independent, immediate changes. Closing an unchanged form needs no confirmation; closing pending edits asks before discarding them.

---

### Related topics

[Proxy repositories](proxy.md) · [Composite repositories](composite.md) · [Access rules](security.md)

## Memory caches {#caches}

Caches hold repository structures and parsed documents; payload storage remains authoritative. On-demand loading is the default. Administrators can clear one repository and its delegates, or all repositories. The replica option also notifies other application instances. Shared parsed documents affect all repositories and are only cleared when selected. Existing resolution scopes rebuild their local state after a manual purge. Configuration supports disabled, on-demand, structural and full warm-up, with bounded capacity.
