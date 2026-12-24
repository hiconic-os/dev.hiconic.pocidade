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

**Wo werden Rechte verwaltet?** Globale Zugriffsregeln gelten automatisch vor den Regeln jedes Repositories. Der Zugriffsregel-Vorrat enthält dagegen nur Bausteine: Speichern dort aktiviert keine Rechte. Ohne Repository-Bindung ist ein Baustein überall verfügbar; mit Bindung nur im betreffenden Repository. Eine Referenz bleibt mit dem Baustein verbunden, eine Kopie ist unabhängig. Regelgruppen dienen der benannten Gliederung und ändern die Auswertungslogik nicht; leere Gruppen haben keine Wirkung. Die Vorlage „Alles erlauben“ umfasst auch anonymes Veröffentlichen, Löschen und Verwalten. Sie beendet die Auswertung nicht, spätere Regeln können sie überschreiben. Veröffentlichen umfasst das Hochladen von Artifact-Parts.

Im Vorrat unterscheiden wir **Gespeicherte Bausteine** und **Mitgelieferte Beispiele**. Entscheidend ist die Verwendung, nicht der Speicherort: Gespeicherte Einzelregeln und Regelgruppen lassen sich referenzieren oder unabhängig kopieren. Beispiele sind Kopierausgangspunkte. Der Chooser zeigt zunächst eine nicht editierbare Vorschau. „Neue Regel“ und „Neue Gruppe“ öffnen unterschiedliche Editoren. Einzelregeln besitzen ein Regelformular ohne künstliche Gruppe. In einer Gruppe öffnet die Bearbeitung einer Einzelregel eine eigene Ebene; „Übernehmen“ überträgt die Änderung in den Gruppenentwurf, Abbrechen verwirft sie. „Kopie anpassen“ verändert nur die einzufügende Kopie, nicht den gespeicherten Baustein. Eine solche ungespeicherte Kopie kann nicht referenziert werden.

---

### Verwandte Themen

[Inhaltsfilter](filters.md) · [Repositories](repositories.md) · [Problemlösung](diagnostics.md)
