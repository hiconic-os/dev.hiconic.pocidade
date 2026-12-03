<!-- help: search; revision: 5 -->
# Artifact-Suche

## Suchen {#query}

Die Suchfilter stehen wie beim Resolver links, die Ergebnisse rechts. Mit dem Splitter lassen sich die Bereiche vergrößern und verkleinern. Für mehr Platz können die Controls eingeklappt werden; Filter und Treffer bleiben erhalten. Beide Bereiche scrollen unabhängig.

Suchen Sie nach Gruppe, Artifact oder Version, optional in einem Repository. Ergebnisse beachten Ihre Rechte. Bei Proxies sind gecachte oder lokal hochgeladene Inhalte bekannt, nicht der gesamte unbekannte Upstream.

## Repository-Auswahl {#repositories}

Repository-Felder unterstützen auch Tippen mit Namensvorschlägen. Tab oder Enter ergänzt einen eindeutigen Präfix; unvollständige Ergebnisse gelten nie als eindeutig. Eine konkrete Auswahl übernimmt nur bekannte Repositories der passenden Art. Für längere Listen bleibt der Picker mit Filter und Scrolling verfügbar. Der Repository-Suchfilter erlaubt zusätzlich freie Muster.

Ein leeres Repository-Feld durchsucht alle gespeicherten Repositories. Geben Sie einen exakten Namen oder ein Muster für den ganzen Namen ein: * steht für beliebig viele Zeichen, ? für ein Zeichen. Der Picker neben dem Feld wählt ein bestehendes Maven-Repository. Sein Dialog filtert nach Namensteilen oder Mustern und lädt beim Scrollen weitere Seiten. Die Auswahl ändert nur die Eingabe; Suchen wendet sie an. Escape oder Abbrechen erhält die bisherige Eingabe. Inhaltsrechte gelten weiterhin für jeden Treffer; passende Views behalten ihre Versionsbeschränkungen.

## Gespeicherte Suchregeln {#rules}

Wählen Sie mit dem Picker im Suchformular eine gespeicherte Auswahlregel und wenden Sie Suchen an. Der gemeinsame Dialog erlaubt auch Bearbeiten und Anlegen; Ohne Regel entfernt den Filter. Die Regel bleibt in der URL und beim Umschalten zwischen gruppierten und versionierten Treffern erhalten. Sie wirkt auf sichtbare, lokal bekannte Versionen. latest wird vor Suchtext und Koordinatenfiltern ermittelt. Eine Repository-lokale Regel wählt ihr eigenes Repository. View-bezogene Regeln benötigen ein konkretes Repository. Suchregeln erteilen keine Inhaltsrechte.

## Ergebnisse {#results}

Wählen Sie gruppierte Artifacts mit Versions-Badges oder eine Zeile je Version. Scrollen lädt weitere Seiten. Ein unversioniertes Artifact zeigt seine Metadaten; eine Version führt zu den Dateien. Spaltenköpfe ändern die Sortierung.

## Arbeitsbereich-Tabs {#tabs}

Das + neben der Maven-Suche öffnet eine unabhängige Suche. Artifact- und Resolver-Links können weitere Tabs öffnen, sodass Treffer erhalten bleiben. Der Splitter teilt Ergebnisse und Details, ohne die äußeren Tabs wegzuscrollen.

---

### Verwandte Themen

[Dateien und Metadaten](parts.md) · [Abhängigkeitsauflösung](resolver.md)
