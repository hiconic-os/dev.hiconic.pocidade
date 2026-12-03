<!-- help: filters; revision: 2 -->
# Artifact filter

## Coordinate match {#coordinates}

An artifact filter restricts the responsibility of a proxy or remote source. It neither restricts uploads nor grants permissions. Native repositories derive membership from stored content. Leave the filter empty for unrestricted responsibility.

## Filter groups {#groups}

Use the shared rule language: coordinate comparisons, and, or, not and @rule references. References are frozen when saving the repository. latest and requiredByViews cannot be used here.

## Examples {#examples}

groupId matches "com.aspose.**" selects descendants; add groupId is "com.aspose" for the root. version in "[1.0,2.0)" restricts versions. Missing coordinates remain undecided until known.

---

[←](start.md) · [↔](repositories.md)
