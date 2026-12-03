<!-- help: selection-rules; revision: 2 -->
# Selection rules

## Rule management {#manage}

Manage named selection rules in the workspace tab. The chooser dialog uses the same editor and can create rules before selecting them. A stable key, display name and description explain each rule. Save before choosing; use Create a copy for an independent variation.

## Rule scope {#scope}

A rule is global or belongs to one repository. Local rules can reference global rules and rules of the same repository. Global rules reference global rules. The repository used for evaluation is chosen separately. Scope changes use a new copy.

## Expression {#expressions}

Combine expressions with and, or, not and parentheses. Fields are groupId, artifactId and version. Text comparisons use is or matches; versions use in. groupId matches "foo.bar.*" selects direct descendants, while "foo.bar.**" includes deeper descendants. Both exclude foo.bar itself. latest("#.#~") selects the newest version of each numeric minor interval per artifact. latest("1.1~") and latest("[1.0,2.0)") use concrete intervals. Qualifier placeholder patterns are not yet defined.

## Rule references {#references}

Use @name, @global/name or @repo/name. Ambiguous unqualified names are errors. References bind to stable identities; renaming a key preserves saved references. Cycles and deletion of referenced rules are rejected. The Used by tab shows direct saved rule references.

## Preview {#preview}

Evaluate against versions already known in a repository. All boolean operands use the same inventory; a version condition does not change the winners selected by latest. requiredByViews confirms candidate artifacts through their repositoryview.yaml part and can fetch definition files. It selects matching known versions and definition references. The preview is not a full upstream inventory or an import.

The candidate expression in `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` independently chooses potential views from the full inventory. Actual descriptors confirm their nature; the quality argument accepts `any`, `release` or `development`. View definitions and their dependencies are evaluated without normal repository content filters. Only afterward is the resulting version set combined with the outer import rule, for example `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. This imports the newest version in each minor line plus versions required by selected release views, within the requested group.

---

[Cleanup preview](cleanup.md) · [Repository views](views.md)

`requiredByViews(...)` includes the view artifacts themselves, their transitive view definitions and the parent/BOM descriptors needed to reconstruct them, as well as the versions selected by their filters. No view repository has to be created for this. A deletion rule such as `not requiredByViews(artifactId matches "*-release", quality: "release")` therefore retains those release-view artifacts and their content together. Outer boolean conditions still apply normally; release-marker protection is a separate setting.
