<!-- help: cleanup; revision: 1 -->
# Bereinigungsvorschau

## Bereinigungsregeln {#rules}

Eine benannte Regel gilt für ein natives Maven-Repository. Group und Artifact werden mit regulären Ausdrücken vollständig abgeglichen; leere Felder schließen alles ein. Der Versionsbereich begrenzt die Kandidaten. Der Schutz neuester Versionen betrachtet die gesamte Haupt- oder Nebenversionslinie, auch außerhalb dieses Bereichs. Das Mindestalter bezieht sich auf den neuesten bekannten Part-Upload. Unvollständige Veröffentlichungen und aktivierte Release-Markierungen bleiben geschützt.

## Schutzquellen {#sources}

Verbundene View-Repositories werden über den Repository-Graphen gefunden. Release, Entwicklung oder alle Qualitäten sind wählbar; Views ohne Qualitätsangabe bleiben vorsichtshalber einbezogen. Explizit gewählte View-Repositories ergänzen diese Auswahl. Historische View-Artefakte können mit Basis-Repository, Dependencies, Qualität und Repository-Zuordnungen geschützt werden, ohne einen weiteren Endpunkt anzulegen. Erforderliche Views werden frisch aufgelöst. Definitionen, Locks und wirksame View-Filter schützen physische Versionen. Scheitert eine Schutzquelle, bleiben sonst ungeschützte Versionen ungeklärt.

## Ergebnisse {#results}

Nur Vorschau: Es werden keine Artefakte oder Dateien gelöscht. Jeder Lauf öffnet einen eigenen Workspace-Tab und speichert einen unveränderlichen Stand einschließlich Regel und Schutzbegründungen. Nach Status oder Koordinaten filtern, sortieren und weitere Seiten laden. Eine ausgewählte Zeile zeigt ihre Begründungen; Artefaktlinks öffnen normale Artefakttabs. Referenzierte Größe ist wegen gemeinsam genutzter Inhalte kein freigebbarer Speicherplatz. Die Berechnung liest seitenweise und begrenzt eine Vorschau derzeit auf 10.000 ausgewählte Versionen. Für größere Repositories die Regel eingrenzen. Zeitplanung und Löschung sind noch nicht verfügbar.

---

[Repository-Sichten](views.md) · [Repositories](repositories.md)
