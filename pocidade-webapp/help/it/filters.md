<!-- help: filters; revision: 2 -->
# Filtro degli artifact

## Corrispondenza coordinate {#coordinates}

Il filtro limita la competenza di una fonte proxy o remota. Non limita i caricamenti né concede permessi. I repository nativi conoscono il proprio contenuto. Vuoto significa competenza illimitata.

## Gruppi di filtri {#groups}

Usa il linguaggio condiviso: confronti di coordinate, and, or, not e riferimenti @regola. I riferimenti vengono fissati al salvataggio. latest e requiredByViews non sono ammessi qui.

## Esempi {#examples}

groupId matches "com.aspose.**" seleziona i sottogruppi; groupId is "com.aspose" include la radice. version in "[1.0,2.0)" limita le versioni. Le coordinate sconosciute restano indeterminate.

---

[←](start.md) · [↔](repositories.md)
