<!-- help: selection-rules; revision: 2 -->
# Auswahlregeln

## Regelverwaltung {#manage}

Im Workspace-Tab lassen sich benannte Auswahlregeln verwalten. Der Auswahldialog nutzt denselben Editor und erlaubt auch das Anlegen. Schlüssel, Anzeigename und Beschreibung erläutern eine Regel. Vor der Auswahl speichern; für unabhängige Varianten eine Kopie erstellen.

## Geltungsbereich {#scope}

Eine Regel gilt global oder gehört zu einem Repository. Lokale Regeln dürfen globale Regeln und Regeln desselben Repositories referenzieren. Globale Regeln referenzieren globale Regeln. Der Sichtbereich für die Auswertung wird getrennt gewählt. Einen anderen Geltungsbereich erhält eine Kopie.

## Ausdruck {#expressions}

Ausdrücke mit and, or, not und Klammern verknüpfen. Felder heißen groupId, artifactId und version. Text wird mit is oder matches verglichen, Versionen mit in. groupId matches "foo.bar.*" umfasst direkte Untergruppen, "foo.bar.**" auch tiefere. foo.bar selbst ist jeweils ausgenommen. latest("#.#~") wählt je Artifact die neueste Version jedes numerischen Minor-Intervalls. latest("1.1~") und latest("[1.0,2.0)") verwenden konkrete Bereiche. Qualifier-Platzhaltermuster sind noch nicht definiert.

## Regelreferenzen {#references}

Referenzen lauten @name, @global/name oder @repo/name. Mehrdeutige unqualifizierte Namen werden abgewiesen. Gespeicherte Referenzen binden stabile Identitäten und überleben Umbenennen. Zyklen und das Löschen referenzierter Regeln sind gesperrt. „Verwendet von“ zeigt direkte gespeicherte Regelreferenzen.

## Vorschau {#preview}

Die Vorschau wertet bereits bekannte Versionen eines Repositories aus. Alle Teilausdrücke nutzen dasselbe Inventar; ein Versionsvergleich verändert die Latest-Gewinner nicht. requiredByViews prüft Kandidaten über ihren repositoryview.yaml-Part und kann Definitionsdateien nachladen. Ausgewählt werden passende bekannte Versionen und Definitionsreferenzen. Diese Vorschau ist weder ein vollständiges Upstream-Inventar noch ein Import.

Der Kandidatenausdruck in `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` wählt mögliche Views unabhängig aus dem vollständigen Überblick aus. Erst der Descriptor bestätigt die Natur; die Qualität erlaubt `any`, `release` oder `development`. View-Definitionen und ihre Abhängigkeiten werden ohne normale Repository-Inhaltsfilter ausgewertet. Erst danach wird die ermittelte Versionsmenge mit der äußeren Importregel kombiniert, etwa `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. Dies importiert innerhalb der gewünschten Gruppe die neueste Version jeder Minor-Linie sowie die von ausgewählten Release-Views benötigten Versionen.

---

[Bereinigungsvorschau](cleanup.md) · [Repository-Sichten](views.md)

`requiredByViews(...)` umfasst neben den durch die Filter ausgewählten Versionen auch die View-Artefakte selbst, ihre transitiv benötigten View-Definitionen und die zur Rekonstruktion benötigten Parent-/BOM-Descriptoren. Dafür muss kein View-Repository angelegt werden. Eine Löschregel wie `not requiredByViews(artifactId matches "*-release", quality: "release")` erhält somit diese Release-View-Artefakte gemeinsam mit ihrem Inhalt. Äußere boolesche Bedingungen gelten weiterhin normal; der Schutz von Release-Markierungen ist eine getrennte Einstellung.
