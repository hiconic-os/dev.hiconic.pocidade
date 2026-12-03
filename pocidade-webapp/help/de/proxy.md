<!-- help: proxy; revision: 4 -->
# Proxy-Repositories

## Upstream-URL {#upstream}

Tragen Sie die Maven-Basis-URL ein, keine Artifact-Datei. Fehlende Dateien werden bei Bedarf geholt und gespeichert. Die Suche kennt gecachte und lokal hochgeladene Inhalte, nicht alle unbekannten Upstream-Dateien.

Wähle den **Upstream-Zugriff** unabhängig von der Änderungsquelle. **Maven HTTP** verwendet gewöhnlichen Maven-Zugriff. **GitHub Packages** aktiviert die GitHub-API-Reflection; Eigentümer und Repository müssen zur Maven-URL passen. **Pocidade API** benötigt API-Endpunkt und Repository-Namen. Die Änderungsquelle bestimmt die Aktualisierung, nicht die verfügbaren Anbieter-APIs. Bestehende Konfigurationen werden migriert; beim Anlegen schlägt eine GitHub-URL die passende Zugriffsart vor.

## Upstream-Zugangsdaten {#credentials}

Bei der Anlage eines Proxys kannst Du **Zugangsdaten setzen** aktivieren und Benutzername sowie Passwort oder Token eingeben. Ein Speichern legt Repository und Zugangsdaten atomar an. Die API gibt Passwörter niemals zurück. Für bestehende Proxys dient der separate vertrauliche Dialog; ein leeres Ersatzpasswort behält das gespeicherte Geheimnis. Bei der Umstellung eines bestehenden nativen Repositories zum Proxy muss die neue Natur zunächst gespeichert werden.

## Änderungsquelle {#freshness}

Ein Pocidade-Upstream verwendet automatisch sein Cursor-API. Andere Upstreams können einen artifact-index oder normale Freshness-Fenster verwenden. Ein partieller Index meldet Änderungen, ohne fehlende Einträge auszuschließen. Versiegelte Metadaten werden nicht regulär aufgefrischt.

Ein vollständiger Artifact-Index liefert automatisch die Repository-Zuständigkeit: Nicht enthaltene Artefakte werden bei diesem Upstream nicht angefragt. Lokale Veröffentlichungen bleiben verfügbar. Einen partiellen Index als reinen Änderungsindex kennzeichnen; er darf unbekannte Artefakte nicht ausschließen. Explizite Artifact-Filter können die Zuständigkeit zusätzlich einschränken.

---

### Verwandte Themen

[Synchronisierung und Übernahme](operations.md) · [Inhaltsfilter](filters.md) · [Maven-HTTP-Zugriff](maven.md)
