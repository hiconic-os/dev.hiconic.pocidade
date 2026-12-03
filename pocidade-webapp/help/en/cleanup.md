<!-- help: cleanup; revision: 1 -->
# Cleanup preview

## Cleanup policies {#rules}

Save a named policy for one native Maven repository. Group and artifact fields are full-match regular expressions; empty fields include everything. The version range limits candidates. Keep latest protects the newest published version in each major or minor line, including versions outside the candidate range. Minimum age uses the newest known part upload. Incomplete publications and selected release markers remain protected.

## Protection sources {#sources}

Related view repositories are discovered through the repository graph. Choose release, development or all qualities; unclassified views remain included conservatively. Explicit view repositories are additional protection sources. Historical view artifacts can be added with a base repository, dependencies, quality and repository mappings without publishing another endpoint. Required views resolve freshly; definition and lock references and effective view filters protect physical versions. Failed sources make otherwise unprotected versions undetermined.

## Results {#results}

Preview only: no artifacts or files are deleted. Each run opens in a new workspace tab and stores an immutable snapshot with its policy and protection reasons. Filter by decision or coordinate, sort and load more pages. Select a row for explanations; artifact links open normal artifact tabs. Referenced size is not estimated freed space because content can be shared. The current planner reads in pages and limits each preview to 10,000 selected versions. Narrow the policy for larger repositories. Scheduling and deletion are not yet provided.

---

[Repository views](views.md) · [Repositories](repositories.md)
