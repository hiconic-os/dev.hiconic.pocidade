<!-- help: diagnostics; revision: 2 -->
# Troubleshooting

## Notifications and reasons {#reasons}

Failed requests create toasts. Open the activity log to inspect the last 100 notifications from this visit, including technical Reason details. Missing credentials and insufficient administration rights lead to the sign-in screen rather than exposing the application.

Known failures receive a clear message or specific handling: expired credentials lead to sign-in, and rule parser errors stay at the editor. Unknown failures initially show only their first message. Open **Technical details** to inspect technical type names and the complete cause tree. Request failures, operation failures and resolution-node details use this presentation.

## Recovery {#recovery}

For a revision conflict, reload before retrying so another administrator's change is not overwritten. For a failed operation, correct its cause and resume. After changing upstream or content constraints, start a new operation; completed cached files remain reusable.

## Inspection {#inspection}

API Explorer exposes modeled requests for experimentation. Explorer allows authorized repository or Reflex administrators to inspect stored data beyond the administration screens. Use the Maven endpoint's `?action=help` for HTTP controls and the resolver for dependency reasoning.

---

### Related topics

[Sync and takeover](operations.md) · [Access rules](security.md) · [Files and metadata](parts.md)
