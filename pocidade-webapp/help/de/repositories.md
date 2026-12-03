<!-- help: repositories; revision: 4 -->
# Repositories

## Repository-Arten {#types}

Native Repositories speichern selbst. Proxies nehmen ebenfalls Uploads an und holen Fehlendes vom Upstream. Verbünde delegieren geordnet; Views beschränken ein Basis-Repository. Delegationen dürfen verschachtelt sein, aber keine Zyklen bilden.

## Konfiguration {#configure}

Vergeben Sie einen stabilen Namen, wählen Sie die Art und speichern Sie. Konfiguration und Rechte haben eigene Tabs. Repository speichern bleibt außerhalb des scrollenden Editors. Upstream-Zugangsdaten werden separat verwaltet und sofort gespeichert.

**Lokalen Dateicache verwenden** speichert Inhalte auf jeder Server-Replika zwischen, unabhängig vom Speicher-Backend. Die Einstellung gilt am physischen Repository, dem der Inhalt gehört; Composites und Views verwenden dessen Einstellung. Änderungen mit Repository speichern sichern. Kapazität, Verzeichnis und gleichzeitige Backend-Zugriffe werden an der Anwendung konfiguriert. Neu geladene Inhalte werden vor der Cache-Freigabe geprüft; vollständige Cache-Einträge können einen Neustart überleben. Ohne Cache wird innerhalb desselben Zugriffslimits direkt aus dem Speicher gestreamt.

Der Cache zählt Treffer und Misses in einer begrenzten, alternden In-Memory-Statistik. Erstmalige Zugriffe werden nicht gespeichert. Wiederholt genutzte Inhalte können während des Downloads synchron mitgeschrieben werden; es gibt keine vorgeschaltete vollständige Pufferung. Bei Platzmangel muss der Nutzen den Austausch vorhandener Dateien mit ausreichendem Abstand rechtfertigen. Laufende Downloads und reservierte Schreibvorgänge zählen zum Budget. Ohne Platz oder bei einem Cache-Schreibfehler wird weiter aus dem Speicher geliefert. Range-Misses bleiben Bereichsabfragen.

## Löschen {#delete}

Löschen erfordert ein leeres Repository ohne Repository-Referenzen. Eine Ablehnung erscheint als Meldung mit detailliertem Reason im Protokoll. Automatische Aufbewahrung und geplantes Cleanup bietet diese Oberfläche noch nicht.

Neue Repositories werden über die Aktion im Repositories-Tab angelegt. **Verwalten** öffnet Konfiguration, Zugriffsregeln und Synchronisierung. Der Speicherstatus bezieht sich auf Konfiguration und Zugriffsregeln; Zugangsdaten und Sync-Regel werden unabhängig sofort gespeichert. Unveränderte Formulare schließen ohne Rückfrage; bei offenen Änderungen wird vor dem Verwerfen gefragt.

---

### Verwandte Themen

[Proxy-Repositories](proxy.md) · [Verbund-Repositories](composite.md) · [Zugriffsregeln](security.md)

## Speichercaches {#caches}

Caches halten Repository-Strukturen und geparste Dokumente vor; der dauerhafte Speicher bleibt maßgeblich. Standardmäßig wird bei Bedarf geladen. Administratoren können ein Repository samt Delegates oder alle Repositories leeren. Die Replikat-Option informiert weitere Anwendungsinstanzen. Gemeinsam geparste Dokumente betreffen alle Repositories und werden nur auf Wunsch verworfen. Bestehende Resolution-Scopes bauen ihren lokalen Zustand nach manuellem Leeren neu auf. Konfigurierbar sind deaktiviertes, bedarfsgesteuertes, strukturelles und vollständiges Vorwärmen mit begrenzter Kapazität.
