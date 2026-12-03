<!-- help: security; revision: 1 -->
# Zugriffsregeln

## Regelauswertung {#evaluation}

Regeln laufen von oben nach unten: zuerst global, dann am Repository. Die letzte passende Regel entscheidet; Deny und Spezifität haben keinen automatischen Vorrang. Ohne Treffer wird verweigert. Regeln per Ziehen oder Auf/Ab ordnen.

## Zielgruppe {#audience}

Eine Regel kann mehrere Rollen nennen; eine passende Rolle reicht. Alle umfasst auch anonyme Aufrufer und ermöglicht öffentliche Downloads oder Browsing. Technische Rollenbezeichner bleiben beim Sprachwechsel unverändert.

## Aktionen {#actions}

Wählen Sie erlaubte oder verweigerte Aktionen zusammen mit der Inhaltsauswahl. Lesen und Veröffentlichen haben getrennte Rechte. Ein öffentlicher Maven-Endpunkt öffnet nicht die Verwaltung. Abgewiesene Anfragen liefern modellierte Reasons.

---

### Verwandte Themen

[Inhaltsfilter](filters.md) · [Repositories](repositories.md) · [Problemlösung](diagnostics.md)
