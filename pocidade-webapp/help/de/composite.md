<!-- help: composite; revision: 4 -->
# Verbund-Repositories

## Geordnete Delegates {#delegates}

Neue Delegates sind exklusiv bei Fund. Beim Einfügen werden native, gefilterte und danach offene Quellen vorgeschlagen; verbindlich ist die gespeicherte Listenreihenfolge. Pfeile ordnen um. Spätere Änderungen sortieren nicht automatisch. Anwenden ändert den Entwurf, Speichern sichert ihn.

## Artifact-Filter {#filters}

Die Zuständigkeit ergibt sich aus der Quelle. Views beschränken die konfigurierte Basis, ohne Repos einzuführen oder umzuordnen. Native Quellen brauchen keinen manuellen Filter. Rechte bleiben unabhängig.

## Maven-Metadaten {#metadata}

Exklusive Delegates werden in Listenreihenfolge geprüft. Das erste sichtbare Artifact-Angebot bestimmt Versionen und Parts; fehlende Versionen oder Parts werden nicht anderswo ergänzt. Ein fehlendes Artifact erlaubt Fallback, Upstream-Fehler nicht. Liefert keine exklusive Quelle, werden die nicht exklusiven Angebote zusammengeführt.

---

[←](start.md) · [↔](repositories.md)
