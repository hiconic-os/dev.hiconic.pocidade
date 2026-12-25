<!-- help: security; revision: 1 -->
# Zugriffsregeln

## Regelauswertung {#evaluation}

Nur die ausdrücklich am Repository konfigurierten Regeln werden von oben nach unten ausgewertet. Die letzte passende Regel entscheidet; Deny und Spezifität haben keinen automatischen Vorrang. Ohne Treffer wird verweigert. Regeln per Ziehen oder Auf/Ab ordnen.

Benutzer mit einer konfigurierten Administrationsrolle können diese Einstellungen immer reparieren. Inhaltszugriffe und Vorgänge benötigen weiterhin passende Repository-Regeln.

## Zielgruppe {#audience}

Eine Regel kann mehrere Rollen nennen; eine passende Rolle reicht. Alle umfasst auch anonyme Aufrufer und ermöglicht öffentliche Downloads oder Browsing. Technische Rollenbezeichner bleiben beim Sprachwechsel unverändert.

## Aktionen {#actions}

Wählen Sie erlaubte oder verweigerte Aktionen zusammen mit der Inhaltsauswahl. Lesen und Veröffentlichen haben getrennte Rechte. Ein öffentlicher Maven-Endpunkt öffnet nicht die Verwaltung. Abgewiesene Anfragen liefern modellierte Reasons.

Regelgruppen werden in Reihenfolge ausgewertet, auch verschachtelt und mit Referenzen. Eine nicht passende Regel entscheidet nicht. Eine passende terminale Regel beendet die gesamte Auswertung. Inhaltsbedingungen nutzen die gemeinsame Regelsprache mit direkten Koordinaten- und Partvergleichen; `latest` und `requiredByViews` sind hier nicht verfügbar. Die Rechteprüfung erklärt Entscheidungen vor dem Speichern.

Delegiertes Lesen benötigt die Freigabe der Quelle für den konkreten Verbraucher und die Aktivierung am Composite-Delegate oder an der View-Basis. Es gilt nur für Browsen und Download; Veröffentlichen, Löschen und Verwaltung werden nie umgangen. Die Freigabe wirkt nicht automatisch über weitere Delegates hinweg.

**Vorrat und Zusammenstellung:** Ohne passende Regel wird der Zugriff verweigert. Gemeinsame Gruppen wirken nur bei ausdrücklicher Referenzierung. Eine leere Repository-Bindung bedeutet Verfügbarkeit überall, keine automatische Anwendung. Beim Hinzufügen öffnet sich ein einziger Dialog mit einem Seitenstack und Breadcrumb. Die Auswahl bietet direkt neue Einzelregeln, neue Gruppen sowie Vorlagen und gespeicherte Bausteine in einer gemeinsamen Liste. Gespeicherte Bausteine werden als Referenz eingefügt, Vorlagen als unabhängige Kopie. Neue Regeln und Gruppen bleiben zunächst lokale Entwürfe. Eine Gruppe kann erneut die Auswahl öffnen; dabei bleibt es derselbe Dialog. Zurück und Breadcrumb verwerfen nach Bestätigung nur die verlassenen Entwürfe und erhalten den Zustand der übergeordneten Seite. Erst „Kopie im Vorrat speichern“ legt einen wiederverwendbaren Baustein an; die lokale Regel bleibt unabhängig. Die Vorlage „Alles erlauben“ umfasst auch anonymes Veröffentlichen, Löschen und Verwalten, beendet aber die Auswertung nicht.

Die geöffnete Gruppe ist bereits der Seitenkontext und erscheint nicht zusätzlich als Wurzelknoten. Das gilt auch für die Zugriffsregeln eines Repositories. Die Liste beginnt direkt mit ihren Einträgen. „Regel hinzufügen“ fügt stets zur geöffneten Gruppe hinzu, unabhängig von der Auswahl. Zum Einfügen in eine Untergruppe zuerst diese bearbeiten und dort hinzufügen.

---

### Verwandte Themen

[Inhaltsfilter](filters.md) · [Repositories](repositories.md) · [Problemlösung](diagnostics.md)

Rollen werden aus dem aktiven Rollenkatalog der Plattform ausgewählt. Der Dialog bietet Suche und Paging; der Server prüft Katalogbindungen beim Speichern erneut. Die manuelle Eingabe ist eine ausdrückliche Ausnahme: Warnung lesen und bestätigen, dass der Name ungeprüft ist und bei späterer Einführung der Rolle Zugriff vermitteln kann. Es wird keine Plattformrolle angelegt. Manuelle Badges bleiben markiert; eine erneute Katalogauswahl bestätigt die Bindung. Gelöschte Katalogrollen erscheinen als unbekannt und werden nicht still entfernt. Bestehende freie Zuordnungen werden einmalig als manuell übernommen. Die Prüfung erfolgt namensbasiert über getrennte Speicher, nicht durch einen Datenbank-Fremdschlüssel oder automatische Umbenennung.
