# Pocidade operational rule model

Independent transient expression model for reusable artifact-version selections. Its only model dependency is gm root-model. It has no repository/data-model, service-request, ORM metadata or persistence references. The data model does not depend on this artifact. The API references the operational types, and the runtime parses, formats and evaluates them.

RuleExpression has Boolean, Comparison, Reference, Latest and Views specializations. Boolean operators and comparison fields/operators have their own typed enums. A RuleReference contains the stable rule identity bound during validation; its readable key is supplied by the catalog when formatting.

```text
groupId matches "com.braintribe.**"
and latest("#.#~")
```

The language uses and/or/not with normal precedence and parentheses, known groupId/artifactId/version fields, is/matches/in comparisons, @name references and latest/requiredByViews functions. Ambiguous references require @global/name or @repo/name. GroupId globs distinguish one segment (*) and arbitrary depth (**); artifactId globs match ordinary text. Version comparisons reuse VersionExpression and explicitly support numeric fuzzy shorthand. Latest accepts concrete expressions, ~, or numeric placeholder families such as #~ and #.#~. Qualifier placeholder semantics remain undefined and are rejected. Every operand selects from the same evaluation universe.

Named metadata, scope, revision, opaque expression document and derived cross-rule reference index live separately in pocidade-data-model. The versioned serialized envelope belongs to the API; an expression tree is stored as one document, rather than ORM rows per node. No source text is executed as Java or JavaScript.

Build with hc install in this artifact directory. The artifact includes its parent POM reference, model archetype/asset descriptor, Ant build, Eclipse project/classpath/settings and generated model-declaration/npm outputs.
