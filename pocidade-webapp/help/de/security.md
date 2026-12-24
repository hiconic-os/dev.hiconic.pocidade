<!-- help: security; revision: 1 -->
# Zugriffsregeln

## Regelauswertung {#evaluation}

Regeln laufen von oben nach unten: zuerst global, dann am Repository. Die letzte passende Regel entscheidet; Deny und Spezifität haben keinen automatischen Vorrang. Ohne Treffer wird verweigert. Regeln per Ziehen oder Auf/Ab ordnen.

## Zielgruppe {#audience}

Eine Regel kann mehrere Rollen nennen; eine passende Rolle reicht. Alle umfasst auch anonyme Aufrufer und ermöglicht öffentliche Downloads oder Browsing. Technische Rollenbezeichner bleiben beim Sprachwechsel unverändert.

## Aktionen {#actions}

Wählen Sie erlaubte oder verweigerte Aktionen zusammen mit der Inhaltsauswahl. Lesen und Veröffentlichen haben getrennte Rechte. Ein öffentlicher Maven-Endpunkt öffnet nicht die Verwaltung. Abgewiesene Anfragen liefern modellierte Reasons.

Sequenzen werden der Reihe nach ausgewertet, einschließlich verschachtelter Sequenzen und Referenzen. Eine nicht passende Regel trifft keine Entscheidung. Die letzte passende Regel gewinnt, außer eine passende terminale Regel beendet die gesamte Auswertung einschließlich nachfolgender globaler und Repository-Regeln. Benannte Policies können referenziert oder kopiert werden; enthaltene Referenzen bleiben beim Kopieren Referenzen. Vorlagen sind editierbare Ausgangspunkte, keine synchronisierten Stammdatensätze. Inhaltsbedingungen verwenden die gemeinsame Regelsprache mit direkten Koordinaten- und Partvergleichen. Aggregationen wie `latest` und `requiredByViews` sind für Rechteprüfungen nicht verfügbar. Mit der Rechteprüfung lassen sich Entscheidungen vor dem Speichern nachvollziehen.

Delegiertes Lesen benötigt die Freigabe der Quelle für den konkreten Verbraucher und die Aktivierung am Composite-Delegate oder an der View-Basis. Es gilt nur für Browsen und Download; Veröffentlichen, Löschen und Verwaltung werden nie umgangen. Die Freigabe wirkt nicht automatisch über weitere Delegates hinweg.

---

### Verwandte Themen

[Inhaltsfilter](filters.md) · [Repositories](repositories.md) · [Problemlösung](diagnostics.md)
