<!-- help: resolver; revision: 13 -->
# Abhängigkeitsauflösung

## Eingaben {#inputs}

Wählen Sie Repository, Walk und Scope. Terminals verwenden `groupId:artifactId#version`, auch mit Ranges. Strg+Leertaste zeigt bekannte Koordinaten; Pfeile und Enter wählen sie. Classpath löst klassenpfadorientiert auf; transitiver Graph zeigt breitere Abhängigkeitsanalyse.

Tab ergänzt Koordinaten bis zum längsten gemeinsamen Anfang der bekannten Treffer. Bei verbleibender Mehrdeutigkeit bleiben die Vorschläge offen; Pfeiltasten und Enter wählen einen konkreten Treffer. Ein eindeutiger Treffer wird vollständig ergänzt. Aus einer gekürzten Trefferliste leitet der Client keine Eindeutigkeit ab. Beim Öffnen oder Schließen eines Zweigs bleiben vorhandene Baumzeilen und die Scrollposition erhalten; nur neu sichtbare Zeilen werden erzeugt.

Während der Auflösung ist der aktuelle Resolver gegen Klicks und Tastaturänderungen geschützt. Eine sichtbare Ladeanzeige erscheint nach einer Sekunde; kurze Aufrufe blitzen nicht mit einer Maske auf.

Die Auflösung läuft im Hintergrund. Nach einer kurzen Verzögerung zeigt ein Fortschrittsbereich die aktuelle Phase, die Anzahl aufgelöster Abhängigkeiten und die aktuelle Aktivität. Auflösung abbrechen fordert den Stopp an; Wird abgebrochen bleibt bis zum Ende der Aufräumarbeiten sichtbar. Andere Workspace-Tabs bleiben bedienbar. Verdeckte Resolver-Tabs pausieren ihre Statusabfragen und setzen sie bei Auswahl fort. Der Vorgangslink in der Adresszeile bezeichnet diesen Lauf, ohne eine Serveradresse offenzulegen.

Der Graph wird erst nach Abschluss abgeholt. Nach dem Dekodieren im Browser wird die Serverkopie freigegeben. Scheitert Übertragung oder Bestätigung, erneuern berechtigte Statusabfragen die kurze Aufbewahrungsfrist. Ein verwaistes Ergebnis verfällt automatisch, normalerweise nach 60 Sekunden. Nach einem Platform-Neustart, Ablauf oder einer Freigabe ist eine neue Auflösung nötig; Repository und Terminal-Eingaben bleiben im Link erhalten. Die synchrone API steht anderen Verbrauchern weiterhin zur Verfügung.

Jeder Resolver-Tab besitzt seinen eigenen Aktualitäts-Scope für das gewählte Repository. Das erste Auflösen öffnet ihn; weitere Auflösungen in diesem Tab verwenden ihn wieder, auch mit anderen Terminals oder Walk-Einstellungen. **Stand aktualisieren** öffnet einen neuen Scope und löst mit den aktuellen Eingaben erneut auf. Ein Repository-Wechsel verwirft den Scope des Tabs. Andere Resolver-Tabs haben eigene Scopes; Analyse-Untertabs verwenden weiterhin ihren geladenen Graphen. Die angezeigte Uhrzeit kennzeichnet den übernommenen Stand. Das ist ein gemeinsamer Aktualisierungs- und Cachekontext, kein eingefrorener Datenbank-Snapshot.

Scope-Lebensdauer und Aktualität des Repository-Stands sind getrennt. Solange dieser Resolver-Tab und die Browserseite sichtbar sind, verlängern Heartbeats die serverseitige Gültigkeit vor dem Ablauf, normalerweise nach fünf Minuten. Dabei werden weder Metadaten aufgefrischt noch Stand-Uhrzeit oder kompilierte Cache-Einträge verworfen. Verdeckte Tabs pausieren ihre Heartbeats. Ist ein Scope abgelaufen oder ungültig geworden, öffnet das nächste Auflösen automatisch einen neuen; die Aktion wird deshalb nicht gesperrt. Einen vom Server zurückgewiesenen Scope versucht die Auflösung einmal mit einem neuen Scope erneut. **Stand aktualisieren** erzwingt weiterhin sofort einen frischen Stand und eine neue Auflösung.

Die Altersanzeige misst seit der letzten tatsächlichen Aktualisierung: grün unter einer Minute, gelb ab einer Minute, orange ab fünf und rot ab fünfzehn Minuten. Zusätzlich steht das Alter als Text dabei. Heartbeats setzen dieses Alter nicht zurück. Die Farben zeigen das Alter an, keinen Datenbank-Snapshot und keine Garantie, dass andere Clients keine Repository-Daten aktualisiert haben.

Die Koordinaten-Completion arbeitet nun strukturell: Mit `com` beginnen und Tab drücken ergänzt den gemeinsamen Gruppenanfang. Eine Gruppe mit abschließendem `:` führt zu ihren Artifacts. Artifact-Vorschläge enden mit `#`; danach werden Versionen angeboten. Ohne Gruppe ist auch ein Namensfragment des Artifacts möglich. Tab ergänzt bis zur nächsten Mehrdeutigkeit und wählt niemals einen beliebigen Treffer. Pfeiltasten plus Enter oder ein Klick wählen ausdrücklich. Tab überschreitet `:` und `#` automatisch und ergänzt durch alle eindeutigen Ebenen. Erst wenn sich Kandidaten unterscheiden, bleibt es stehen – auch mitten in einem Namen oder einer Version. Passt genau eine vollständige Koordinate, wird sie vollständig eingesetzt. Ctrl+Space zeigt auch im leeren Feld Gruppen. Escape schließt die Vorschläge; danach kann Tab den Fokus normal weiterbewegen. Die Vorschläge umfassen bekannte, berechtigte Inhalte, nicht den gesamten Upstream-Katalog. Der Server ermittelt den gemeinsamen Präfix über alle passenden sichtbaren Kandidaten, auch wenn im Popup nur zwölf Vorschläge erscheinen.

Schmale Terminal-Felder zeigen außerhalb der Bearbeitung bevorzugt Artifact und Version. Die vollständige Koordinate bleibt der tatsächliche Feldwert und steht zusätzlich im Tooltip; Auswählen und Kopieren übernimmt weiterhin alles. Beim Bearbeiten funktionieren Home, End und horizontales Scrollen normal. Nach einer Completion steht der Cursor hinter der Ergänzung. Auch ein Artifact-Namensfragment ohne Gruppe lässt sich ergänzen; Mehrdeutigkeiten müssen eingegrenzt oder ausdrücklich ausgewählt werden.

Titel und Hilfe stehen kompakt im dezent umrahmten Eingabebereich. Die Trennlinie zwischen Eingaben und Ergebnis lässt sich ziehen oder fokussiert mit Links/Rechts, Home und End bedienen. Die Breite wird gespeichert. Formular, Vorgangsprotokoll und Ergebnisbaum behalten ihre eigenen Scrollbereiche.

Die Info-Aktion direkt am Baumknoten öffnet dessen Details als Dialog. Escape oder Schließen führt zurück zum Baum; die reine Zeilenauswahl öffnet keine Details. Das Protokoll behält seinen Platz im Steuerbereich. Auch der Splitter zwischen Hauptmenü und Arbeitsbereich lässt sich ziehen und per Tastatur bedienen; seine Breite wird gespeichert.

Das Panel-Symbol neben dem Resolver-Titel klappt Einstellungen und Protokoll ein; der Graph erhält die volle Breite. Das entsprechende Symbol in der Ergebniszeile holt den Bereich zurück. Eingaben, Breite, Protokoll und aufgeklappte Baumknoten bleiben erhalten; es wird nicht erneut aufgelöst.

## Graphoptionen {#graph}

Graph-Badges schalten Abhängigkeiten, Abhängige, Parents und Imports unabhängig. Parents und Imports sind normalerweise aus. Abhängige stammen aus der geladenen Resolution, nicht aus allen Server-Artifacts. Ein Knotentab untersucht einen anderen Einstieg ohne erneuten Resolve.

## Darstellungsoptionen {#display}

Die Dependency-Spalte, groupId und Scope sind standardmäßig ausgeschaltet. Diese Details lassen sich bei Bedarf einschalten. Gruppen erscheinen weiterhin automatisch, wenn sie Identitäten unterscheiden oder eine Weiterleitung erklären.

Die Artifact-Spalte zeigt die Solution, die optionale Abhängigkeitsspalte gewünschte Version und Identitätsunterschiede. groupId kann verborgen werden, außer zur Unterscheidung. Darstellungsänderungen erhalten offene Knoten. Das Abwählen von Linktypen klappt den Baum auf Einstiege zurück.

## Auflösungsfilter {#filter}

Jede Analyse mit mehreren Einstiegseinträgen bietet ihren eigenen lokalen Filter, etwa Terminals, Ergebnisse, Versionskonflikte und andere Listen mit mehreren Einträgen. Eine Ansicht mit nur einem Einstieg benötigt keinen Listenfilter. Der Zähler zeigt passende / alle Einstiegsknoten; aufgeklappte Beziehungen bleiben vollständig. Jeder Tab behält seine eigene Suchanfrage. Die kompakte Zeile zum Metadatenstand zeigt Sekunden, dann Minuten seit der Aktualisierung, ab einer Stunde die Uhrzeit und ab einem Tag Datum und Uhrzeit. Die Farbe misst weiterhin das Alter der letzten tatsächlichen Metadaten-Aktualisierung; der exakte Zeitpunkt steht im Tooltip.

- Einfacher Text wie `core` sucht ohne Beachtung der Großschreibung in groupId, artifactId und Version.
- CamelCase-Kürzel treffen Namensabschnitte: `GCA` findet `gm-core-api`, `RMo` findet `resource-model`. Jeder Großbuchstabe beginnt den nächsten durch Bindestrich getrennten Abschnitt. Das folgt der Idee des Eclipse-Quick-Imports.
- `*` steht für beliebig viele Zeichen, `?` für ein Zeichen. Muster beziehen sich auf das ganze Feld: `*core*`, `com.braintribe.*:GCA#2.*`.
- `group:artifact#version` schränkt Felder getrennt ein. Leere Felder schränken nicht ein: `:GCA`, `#2.*`, `com.braintribe.gm:`. Einfacher Text innerhalb eines Felds ist eine Teilstringsuche; Wildcards und CamelCase folgen den genannten Regeln.
- Mehrere durch Leerzeichen getrennte Begriffe müssen **alle** passen: `braintribe core #2.*`.
- Einfache Anführungszeichen verlangen einen exakten Feldwert: `'gm-core-api'`.
- Escape oder der Leeren-Button entfernt den Filter. Graphoptionen und aufgeklappte Zweige bleiben erhalten.

Das Vorgangsprotokoll hat eine stabile Größe und eine eigene Scrollbar. Es folgt neuen Einträgen, solange **Scroll Lock** nicht aktiv ist; beim Entsperren springt es zum neuesten Eintrag. Gesamtdauer und Schrittdauern zählen während der Ausführung mit und bleiben danach stehen. Tab-Completion wartet auch auf eine laufende Koordinatenabfrage: Frühes Drücken erfordert keinen zweiten Tastendruck.

Abgeschlossene Protokollschritte zeigen nur Name, Status und Dauer. Der Tooltip am Schritt enthält Zähler und die letzte konkrete Dependency; laufender Fortschritt bleibt direkt sichtbar. Analyse-Tabs werden beim ersten Öffnen aufgebaut und danach behalten. Filter, Optionen, aufgeklappte Zweige und Scrollposition bleiben ohne erneuten Resolve erhalten.

---

### Verwandte Themen

[Artifact-Suche](search.md) · [Dateien und Metadaten](parts.md) · [Problemlösung](diagnostics.md)
