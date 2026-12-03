<!-- help: parts; revision: 1 -->
# Dateien und Metadaten

## Dateien {#files}

Eine Version zeigt ihre Parts tabellarisch; natürliche Reihenfolge setzt das POM zuerst. Classifier und Typ repräsentieren auch wörtliche, nichtkonforme Dateinamen, optisch unterschieden. Auswahl steuert Details. Normale Dateilinks laden herunter.

## Vorschau {#preview}

Textvorschauen enthalten farbiges XML. ZIP und JAR zeigen Archiveinträge; unterstützte Texte lassen sich ansehen oder einzeln herunterladen. Binärdateien erfordern Download. Große Vorschauen und Inventare können mit sichtbarem Hinweis begrenzt werden.

## Prüfsummen {#checksums}

Prüfsummen stehen in den Dateidetails. MD5-, SHA-1-, SHA-256- und SHA-512-Dateien entstehen aus gespeicherten Hashes statt als Duplikate. Hochgeladene Prüfsummen prüfen den Basisinhalt. Signaturen wie `.asc` bleiben eigenständige Dateien.

## Maven-Metadaten {#metadata}

Ein unversioniertes Artifact zeigt sein erstes `maven-metadata.xml`. Versionsbezogene Metadaten stehen bei dessen Dateien. Pocidade pflegt Metadaten und bezieht Upload-Beiträge ein; Verbünde vereinen Delegates. Metadaten sind veränderlich und anders gecacht als unveränderliche Parts.

---

### Verwandte Themen

[Artifact-Suche](search.md) · [Maven-HTTP-Zugriff](maven.md) · [Abhängigkeitsauflösung](resolver.md)
