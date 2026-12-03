<!-- help: search; revision: 5 -->
# Artifact search

## Search {#query}

Search filters are arranged on the left and results on the right, like the resolver. Drag the splitter to resize the panels. Hide the controls to give results more space; filters and results are retained. Each panel scrolls independently.

Search by group, artifact or version, optionally restricted to one repository. Results respect your permissions. Proxies can find content already cached or uploaded locally, not unknown files across their whole upstream.

## Repository selection {#repositories}

Repository fields also support typing with name suggestions. Tab or Enter extends an unambiguous prefix; incomplete result pages never imply uniqueness. Exact selections accept only known repositories of the appropriate kind. The picker remains available for filtering and scrolling through longer lists. The search repository filter additionally accepts free patterns.

Leave the repository filter empty to search all stored repositories. Enter an exact name or a full-name pattern: * matches any sequence and ? matches one character. Use the chooser beside the field to select an existing Maven repository. The dialog filters by a name fragment or pattern and loads further pages as you scroll. Selecting a repository changes only the input; Search applies it. Escape or Cancel keeps the previous input. Content permissions still apply to every result; matching a view uses its version restrictions.

## Saved search rules {#rules}

Choose a saved selection rule with the picker in the search form, then apply Search. The shared chooser can also edit or create a rule; choosing no rule removes this filter. The selected rule is preserved in the URL and when switching grouped or versioned results. Rules operate on visible versions already known locally; latest is evaluated before free text and coordinate filters. A repository-local rule selects its own repository. View-based rules require one concrete repository. Search rules filter results; they do not grant content rights.

## Results {#results}

Choose grouped artifacts with inline versions or one row per version. Scrolling loads further pages. Selecting an unversioned artifact shows its metadata; opening a specific version leads to its files. Sort headers change the requested ordering.

## Workspace tabs {#tabs}

Use the + beside Maven search for an independent search. Artifact and resolver links can open additional tabs so the original result remains available. The splitter adjusts results and details without scrolling the surrounding tabs away.

---

### Related topics

[Files and metadata](parts.md) · [Dependency resolution](resolver.md)
