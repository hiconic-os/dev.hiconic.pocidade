<!-- help: resolver; revision: 13 -->
# Dependency resolution

## Inputs {#inputs}

Choose a repository, walk mode and scope. Enter terminals as `groupId:artifactId#version`, including ranges. Ctrl+Space offers known coordinates; arrows and Enter choose suggestions. Classpath performs classpath-oriented resolution; transitive graph exposes the broader dependency analysis.

Tab extends coordinates to the longest common prefix of the known matches. If ambiguity remains, the suggestions stay open; arrows and Enter select a specific match. A unique match is completed in full. The client does not infer uniqueness from a truncated search result. Expanding or collapsing a branch preserves existing tree rows and scroll position; only newly visible rows are created.

While resolving, the current resolver is protected against clicks and keyboard changes. A visible loading indicator appears after one second; short requests do not flash an overlay.

Resolution runs in the background. After a short delay, a progress panel shows the current phase, completed dependency count and current activity. Cancel resolution requests a stop; Cancelling remains visible until the worker has finished its cleanup. Other workspace tabs remain usable. Hidden resolver tabs pause their status polls and resume when selected. The operation link in the address bar identifies this run without exposing a server address.

The graph is fetched only after completion. Once the browser has decoded it, the server copy is released. If delivery or confirmation fails, authenticated polling renews a short idle retention period. An abandoned result expires automatically, normally after 60 seconds. A platform restart, expiry or an already released result requires a new resolution; its repository and terminal inputs remain in the link. The synchronous API remains available to other consumers.

Each resolver tab owns its repository freshness scope. The first Resolve opens it; subsequent resolves in that tab reuse it, including changes to terminals or walk settings. **Refresh repository state** opens a new scope and resolves again with the current inputs. Changing repositories discards the tab’s scope. Independent resolver tabs have independent scopes; analysis subtabs continue to use their loaded graph. The displayed time identifies when the state was acquired. This is a shared freshness/cache context, not a frozen database snapshot.

Scope lifetime and repository freshness are separate. While this resolver tab and the browser page are visible, heartbeats renew the server lease before it expires (normally five minutes). Renewal does not refresh metadata, change the acquisition time or discard compiled cache entries. Hidden tabs pause heartbeats. If the scope has expired or becomes invalid, the next Resolve automatically opens a fresh one; the button is never blocked just because a scope expired. A scope rejected by the server is retried once with a fresh scope. **Refresh repository state** still forces an immediate fresh state and resolve.

The age badge shows time since the last actual refresh: green below one minute, yellow from one minute, orange from five minutes and red from fifteen minutes. The text also states the age, so color is not the only signal. Heartbeats do not reset this age. These colors describe age, not a database snapshot or a guarantee that no other client has updated repository data.

Coordinate completion now works in structural stages. Start with `com` and press Tab to extend the common group prefix; choose a group ending in `:` to enter its artifacts. Artifact proposals end in `#`; their versions are offered next. Without a group, an artifact-name fragment is also accepted. Tab extends to the next ambiguity, never chooses an arbitrary candidate. Arrow keys plus Enter or a click choose explicitly. Tab automatically crosses `:` and `#` and continues through all unambiguous levels. It stops only where candidates differ, even inside a name or version. If exactly one complete coordinate matches, it is filled in full. Ctrl+Space also lists groups from an empty input. Escape closes the proposals; the next Tab can move focus normally. Suggestions only cover known, authorized content, not the full upstream catalog. The server computes the common prefix over all matching visible candidates even when only twelve proposals fit in the popup.

Narrow terminal fields keep the artifact and version in view when not being edited. The full coordinate is retained as the actual input value and its tooltip; selecting and copying still copies everything. While editing, Home, End and horizontal scrolling work normally. Completion places the caret after the inserted text. An unqualified artifact-name fragment can be completed too, but ambiguities must be narrowed or explicitly selected.

The resolver title and help sit inside its softly framed controls pane. Drag the divider between controls and results to resize, or focus it and use Left/Right, Home or End. Its width is remembered. The form, progress history and result tree keep their own scrolling areas.

Use the info action beside a tree node to open its details in a dialog. Escape or Close returns to the tree; selecting a row alone does not open details. The progress panel keeps its space in the controls pane. The divider between the main menu and workspace also supports dragging and keyboard resizing and remembers its width.

The panel icon beside the resolver title hides its controls and progress history, giving the graph the full width. The corresponding icon in the result header restores them. Inputs, pane width, progress and tree expansion are retained; toggling does not run another resolution.

## Graph Options {#graph}

Graph badges independently enable dependencies, dependers, parents and imports. Parents and imports are normally off. Dependers are computed from the loaded resolution, not all artifacts on the server. Open a node tab to inspect another starting point without resolving again.

## Display Options {#display}

The dependency column, groupId and scope are off by default. Enable these details when needed. Artifact groups still appear automatically to distinguish identities or explain a relocation.

The artifact column shows the solution; the optional dependency column shows the requested version and identity differences. groupId can be hidden unless needed for disambiguation. Display changes preserve expansion. Removing graph link types collapses the tree to its starting nodes.

## Resolution filtering {#filter}

Every analysis with multiple starting entries offers its own local filter, including Terminals, Solutions, Clashes and other multi-entry lists. A single-root view does not need an entry-list filter. The counter shows matching roots / all roots; expanded relationships stay complete. Each tab retains its own query. The compact metadata-state line shows seconds ago, minutes ago, then the acquisition time after one hour (date and time after one day). Its color still measures age since the last actual metadata refresh; the exact timestamp is available on hover.

- Plain text, such as `core`, matches groupId, artifactId or version, ignoring case.
- CamelCase abbreviations match artifact name segments: `GCA` matches `gm-core-api`; `RMo` matches `resource-model`. Each uppercase letter starts the next hyphen-separated segment. This follows the Eclipse quick-import idea.
- `*` means any number of characters, `?` one character. Patterns match the whole field: `*core*`, `com.braintribe.*:GCA#2.*`.
- Use `group:artifact#version` to address fields separately. Empty fields impose no restriction: `:GCA`, `#2.*`, `com.braintribe.gm:`. Ordinary text within a field is a substring; wildcards and CamelCase follow the rules above.
- Several space-separated terms must **all** match: `braintribe core #2.*`.
- Single quotes request a literal whole-field match: `'gm-core-api'`.
- Escape or the clear button removes the filter. Graph options and branch expansion are retained.

The progress panel has a stable size and its own scrollbar. It follows new entries unless **Scroll lock** is enabled; unlocking jumps to the latest entry. Total duration and individual step durations count while running and stay fixed after completion. Tab completion also waits for a pending coordinate lookup, so pressing Tab early does not require a second keypress.

Completed progress steps show only name, status and duration. Hover over a step to see counts and the last concrete dependency; active progress remains visible inline. Analysis tabs are built on first use and retained afterward, preserving filters, options, expanded branches and scroll position without a new resolve.

---

### Related topics

[Artifact search](search.md) · [Files and metadata](parts.md) · [Troubleshooting](diagnostics.md)
