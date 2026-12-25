<!-- help: operations; revision: 12 -->
# Repository-Vorgänge

## Synchronisierung {#sync}

Synchronisierung benötigt Artifact- und Part-Reflexion des Upstreams. Sie importiert ausgewählte Versionen und prüft Payloads anhand von Inventur- oder HTTP-Hashes, ersatzweise einer Checksum-Datei. Checksums werden virtuell ausgeliefert; Signaturen bleiben echte Parts. Höchstens fünf Parts werden parallel übertragen. GitHub-Inventuren verwenden gespeicherte GraphQL-Seiten mit sichtbaren Seiten- und Versionszählern.

## Übernahme {#takeover}

Stelle Publisher auf Pocidade um und beende Upstream-Veröffentlichungen vor der Übernahme. Vollständige Reflexion und abschließende Verifikation sind erforderlich; eine eingeschränkte Synchronisierung reicht nicht. Das Repository wird nativ und behält Namen, URL, Rechte und Inhalt. Eine damit unvereinbare Synchronisierungsplanung wird deaktiviert.

## Vorgangssteuerung {#control}

Öffne einen Vorgang aus der Repositoryliste oder der globalen Vorgangsübersicht. Sein eigener Haupttab zeigt unveränderliche Eingaben, Aktivität, Auswahl und Diagnose. Das Phasenprotokoll enthält Zähler, Fortschritt, Ergebnisse und modellierte Fehlerursachen. Pause erhält Checkpoints; Abbrechen stoppt weitere Arbeit und beendet nötige Payload-Freigaben. Unterbrochene laufende Arbeit wird nach Neustart mittels Datenbank-Leases fortgesetzt, auch über Replicas hinweg. Neuer Vorgang mit diesen Eingaben öffnet eine getrennte bearbeitbare Ausführung. Das Entfernen der Historie löscht keine Repository-Inhalte.

Ein unterbrochener laufender Vorgang setzt denselben Schritt am Checkpoint fort. Eingefrorene Auswahl, ermittelte Partlisten und verifizierte Übertragungen bleiben erhalten; gespeicherte GitHub-Inventarseiten können lokal wiederhergestellt werden, ohne den Remote-Scan zu wiederholen. Vor der Fortsetzung zeigt frühere Abschnitte desselben Vorgangs, keine getrennten Vorgänge. Manuell pausierte Arbeit bleibt pausiert. Erneut ausführen öffnet eine neue bearbeitbare Ausführung mit denselben Eingaben. In schmalen Fenstern schalten Sie zwischen Eingaben und Fortschritt um.

## Regelbasierte Löschung {#delete}

Löschung betrifft den lokalen Speicher nativer oder Proxy-Repositories. Delegates eines Composites oder die Basis eines Views werden nicht implizit gelöscht. Löschung starten ermittelt zuerst eine paginierte Auswahl und wartet auf Löschung bestätigen. Für jede Version und jeden Part werden Rechte geprüft. Geänderte ausgewählte Inhalte stoppen die Ausführung; später veröffentlichte Versionen liegen außerhalb der eingefrorenen Auswahl. Nach Strukturdaten in Batches werden unreferenzierte Payloads freigegeben. Geteilte Payloads bleiben erhalten. Ein Proxy kann Inhalte später erneut laden. Eine ausdrücklich aktivierte zeitgesteuerte Löschung wartet nicht auf interaktive Bestätigung.

Die eingefrorene Auswahl erscheint kompakt als Tabelle mit Filter und Infinity Scroll. Artifact-Links öffnen den normalen Detailtab. Die Fragezeichen-Aktion zeigt die Auswahlbegründung in einem eigenen Dialog samt eingefrorener Regel; Begründungen vergrößern nicht alle Tabellenzeilen. Anzeigen, Filtern und Nachladen berechnen die Löschmenge nicht neu.


Die Upstream-Bereinigung hat einen eigenen Tab am Proxy-Repository. Sie löscht Versionen im entfernten Repository; der lokale Proxy-Cache bleibt erhalten. Dafür sind separate Verwaltungszugangsdaten einzutragen. Die normalen Lesezugangsdaten werden niemals zum Löschen verwendet. Zusätzlich braucht der Aufrufer für jede ausgewählte Version das Recht `deleteUpstream`. Eine Regel wählt aus, was GELÖSCHT wird. Schutz ist deshalb als Ausschluss auszudrücken, etwa `groupId is "com.example" and not latest("#.#~")`. Die eigene Artifact-Index-Familie ist stets ausgeschlossen.

Ein manueller Lauf friert die Upstream-Auswahl ein und wartet auf Bestätigung. Beim Fortsetzen bleibt diese Auswahl bestehen. GitHub nutzt den vollständigen GraphQL-Katalog und stabile REST-Versionskennungen. Pocidade delegiert begrenzte exakte Auswahlen an idempotente entfernte Löschvorgänge. Generisches Maven benötigt einen als vollständig deklarierten Artifact-Index und HTTP DELETE auf einem Versionsverzeichnis; Metadatenänderungen benötigen starke ETags und bedingte Updates. Fehlende Fähigkeiten führen zu einem Fehler statt zu einem geratenen alternativen Löschverfahren.

Metadaten werden pro Artifact gebündelt gepflegt. GitHub und Pocidade verwalten ihre Maven-Metadaten selbst; bei generischem Maven werden Versionslisten und Prüfsummendateien ausdrücklich korrigiert. Ein konfigurierter Artifact-Index erhält Löscheinträge. Offene Korrekturen werden gespeichert und verhindern das Entfernen der Historie sowie konkurrierende Repository-Vorgänge, bis sie erfolgreich fortgesetzt wurden. Abbrechen stoppt weitere Löschungen und schließt nötige Korrekturen ab; Pause oder Shutdown erhält sie für den Wiederanlauf. Lokale Löschung und Upstream-Bereinigung haben getrennte Zeitpläne. Automatische Läufe brauchen keine interaktive Bestätigung.

## Arbeitsbereiche {#workspace}

Repositories öffnet die Maven-Repositoryübersicht. Verwalten öffnet für jedes Repository einen eigenen Haupttab mit Konfiguration, Zugriffsregeln, Synchronisierung und Löschung. Die Vorgangsbereiche enthalten Auswahlregel, Zeitplanung und die Liste zugeordneter Ausführungen. Synchronisierung oder Löschung ausführen öffnet die konkrete Vorgangsseite und beginnt unmittelbar; eine manuelle Löschung wartet nach der Ermittlung weiterhin auf Bestätigung. Eine einmalige Ausführung öffnet dieselbe Seite zunächst zur Eingabe und verändert keine gespeicherte Vorgabe. Eine leere Regel wählt alle passenden Inhalte. Die globale Vorgangsübersicht verlinkt auf die Vorgangsseiten. Maven und NPM sind getrennte Navigationsbereiche; einen zusätzlichen Overview-Einstieg gibt es nicht.

## Zeitpläne und Historie {#schedule}

Eine Regel bestimmt den Inhalt, ein Zeitplan den Termin und ein Vorgang eine konkrete Ausführung. Der Dialog unterstützt Intervalle, tägliche Uhrzeiten und Wochentage mit einer IANA-Zeitzone wie Europe/Berlin. Aktivieren startet die Automatik; Deaktivieren erhält die Einstellungen. Verpasste Termine erzeugen höchstens eine Nachholausführung. Offene Repository-Arbeit verschiebt einen neuen Start. Kalendertermine berücksichtigen Sommerzeit und laufen bei doppelten Uhrzeiten einmal. Claim und Vorgangsanlage werden replicaübergreifend gemeinsam gespeichert. Das Speichern delegiert die Repository-Rollen des Aufrufers; aktuelle Inhaltsrechte werden während der Ausführung geprüft.

Manuelle Vorgänge bleiben bis zur ausdrücklichen Entfernung erhalten. Automatische Vorgänge kopieren beim Anlegen ihre Aufbewahrungsfristen für Erfolg, Fehler und Abbruch, standardmäßig 30, 90 und 30 Tage. Die Frist beginnt beim Abschluss; spätere Änderungen wirken nicht rückwirkend. Historie aufbewahren nimmt einen Vorgang aus der Bereinigung aus. Laufende, pausierte oder noch offene Payload-Bereinigung wird nie automatisch entfernt. Historienbereinigung arbeitet in Batches und betrifft Verwaltungsdaten und Checkpoints, keine Artifact-Daten.

[Rules](selection-rules.md) · [Parts](parts.md)


Bei lokalen Löschungen in einem nativen Maven-Repository lässt sich im Zeitplandialog zusätzlich eine gespeicherte Cleanup-Richtlinie für dieses Repository wählen. Die Auswahlregel bestimmt Kandidaten; die Richtlinie schützt neueste Versionen, Release-Markierungen und konfigurierte Views. Sofortiges Ausführen übernimmt beide Einstellungen, eine einmalige Löschung beginnt unabhängig davon. Jeder geplante Lauf friert die aktuelle Richtlinie ein und wertet ihre Schutzquellen frisch aus, ohne interaktive Bestätigung. Eine fehlende Richtlinie oder nicht auflösbare erforderliche View stoppt den Cleanup, statt den Schutz wegzulassen. Referenzierte Richtlinien können erst nach Entfernen aus dem Zeitplan gelöscht oder auf ein anderes Ziel geändert werden; bestehende Vorgänge behalten ihre Snapshots. Ein fehlerhafter Zeitplan lässt sich weiterhin deaktivieren.

## Dependency-Import {#dependency-import}

Wähle Quellrepository (auch ein Composite), ein Ziel mit Storage und Terminal-Koordinaten. Remote-Quellen greifen ohne eigenen Storage auf Upstreams zu; neue Remote-Repositories sind zunächst nur für Administratoren zugänglich. Der Import verwendet einen festen Download-Walk wie Jinni, ohne Classpath-Clash-Reduktion. Standardmäßig erfasst runtime compile und runtime, jedoch keine optionalen Dependencies. compile erfasst zusätzlich provided; test umfasst compile und test. Mehrere gewählte Scopes werden kombiniert. Parents, importierte BOMs und Relocations bleiben enthalten. So wird die unbeschränkte Traversierung fremder Test- und optionaler Integrationen vermieden. Die Part-Reflexion umfasst konforme und freie Dateinamen; leere Part-Vorgaben ermitteln alle verfügbaren Parts.

Der Vorgang resolved einmal, speichert eine komprimierte modellierte Analyse und friert konkrete Versionen, POM-Hashes und das Part-Manifest ein. Der Analyse-Browser zeigt Terminals, Solutions, Lizenzen und Part-Identifikationen in dieser Reihenfolge. Clashes, Unresolved und Incomplete erscheinen nur mit Einträgen. Die Nutzer einer Lizenz oder eines Parts öffnen einen Artifact-Tab. Artifact-Links zeigen vor Abschluss zur Quelle, danach zum Ziel. Kategorie-Badges und Filter grenzen die Anzeige ein. Das Vorgangsprotokoll bleibt unter Aktivität.

Vor der Bestätigung lässt sich der Import per Artifact-Checkboxen und Teilbaum abwählen reduzieren. Die Teilbaumaktion verfolgt Dependencies, Parents und Imports; damit können auch gemeinsam benötigte Dependencies abgewählt werden. Ein Hinweis bleibt sichtbar: Die verbleibende Auswahl ist nicht garantiert vollständig. Unter Part-Identifikationen kann etwa :jar.sigstore.json für alle Artifacts abgewählt werden. POMs bleiben für gewählte Artifacts vorgesehen. Auswahl zurücksetzen stellt alles wieder her. Änderungen werden sofort mit Revisionsprüfung serverseitig gespeichert, ohne Ranges neu aufzulösen. Die Bestätigung sperrt die Auswahl. Ziel-Badges zeigen vorhandene Dateien im Verhältnis zu geplanten Dateien zum Zeitpunkt der Vorbereitung; die Übertragung prüft die Existenz erneut.

Lizenzkategorien unterscheiden permissiv, Copyleft, eingeschränkt, proprietär, unbekannt und fehlend. Bei Vererbung gilt die nächste POM-Deklaration mit Herkunft. Mehrere Lizenzen bedeuten nicht automatisch AND oder OR. Lizenzerwartungen verlangen Prüfung, Open Source oder permissive Lizenzen; unklare oder abweichende Angaben benötigen Bestätigung und sind keine endgültige Sperre. Die Kategorien sind eine Prüfhilfe, keine rechtliche Freigabe. Fehlende Dependencies oder Dateien behalten erreichbare Ergebnisse und Reasons. Vorhandene Dateien werden übersprungen; widersprechende bekannte Hashes und korrupte Downloads bleiben Fehler. Bis zu fünf Parts werden parallel und hashgeprüft übertragen. Fortsetzen erhält Dateien, konkrete Versionen und Auswahl. Das Entfernen des Verlaufs löscht eigene Analyseresourcen und Manifeste, niemals importierte Artifacts.


Transferdiagnostik steht im Bereich Diagnostik des Vorgangs: aggregierte Zeiten, HTTP-Statuscodes und Checksum-Quellen statt einzelner Protokollzeilen. Parallele und verschachtelte Zeiten überlappen. Leere Upstream-Versionen bleiben in der Auswahl als Warnung erhalten; ein Prefill läuft weiter, eine Übernahme bleibt bis zur Klärung blockiert.
