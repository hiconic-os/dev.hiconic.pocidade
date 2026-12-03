<!-- help: maven; revision: 1 -->
# Maven-HTTP-Zugriff

## Repository-URLs {#urls}

Maven beginnt üblicherweise bei `/maven/<repository>/`; Deployment-Konfiguration kann das ändern. Der Browsing-Link zeigt die tatsächliche URL. Das Verwaltungs-API liegt separat unter `/api/v1/pocidade`; die Webapp nutzt Web-RPC.

## Verzeichnisse durchsuchen {#browsing}

Verzeichnisse bieten HTML-Browsing mit klickbaren Koordinaten. JSON oder YAML wählen Sie über Accept oder etwa `?accept=application/json`. `?action=help` beschreibt Parameter und Methoden. Archive nutzt `action=archive`; normale Dateiklicks bleiben Downloads.

## Downloads und Veröffentlichung {#downloads}

GET lädt herunter, HEAD liefert Dateikopfzeilen, PUT veröffentlicht in beschreibbare native oder Proxy-Repositories, OPTIONS nennt Methoden. POST und DELETE ergeben 405; Parts werden über das Verwaltungs-API gelöscht. Downloads liefern verfügbare Prüfsummen- und Cache-Header. Metadaten haben kürzere Aktualität als unveränderliche Dateien.

Datei-Downloads melden `Accept-Ranges: bytes`. GET unterstützt einen einzelnen Bereich wie `Range: bytes=0-1023`, `bytes=1024-` oder `bytes=-1024`. Ein erfüllbarer Bereich liefert 206 mit Content-Range und passender Content-Length; ein unerfüllbarer liefert 416 mit `Content-Range: bytes */size` und einer InvalidArgument Reason. HEAD ignoriert Range. Ein passender starker ETag in If-Range erlaubt den Teiltransfer; sonst wird die vollständige Darstellung mit 200 geliefert. HTTP-Datumswerte gelten nur für unveränderliche Dateien. Unbekannte Einheiten und Mehrfachbereiche führen zur vollständigen Antwort. Checksum-Header beschreiben die Gesamtdatei; fortgesetzte Downloads müssen nach dem Zusammensetzen geprüft werden. Ein Proxy-Miss lädt und prüft zunächst die ganze Datei. `/maven/?action=help` enthält curl-Beispiele und Header-Details.

---

### Verwandte Themen

[Repositories](repositories.md) · [Dateien und Metadaten](parts.md) · [Zugriffsregeln](security.md)
