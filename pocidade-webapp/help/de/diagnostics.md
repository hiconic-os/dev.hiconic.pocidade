<!-- help: diagnostics; revision: 2 -->
# Problemlösung

## Meldungen und Reasons {#reasons}

Fehlgeschlagene Anfragen erzeugen Toasts. Das Aktivitätsprotokoll enthält die letzten 100 Meldungen dieses Besuchs samt technischen Reason-Details. Fehlende Anmeldung oder Verwaltungsrechte führen zur Anmeldemaske statt zur offenen Anwendung.

Bekannte Fehler erhalten einen verständlichen Text oder eine passende Behandlung: Abgelaufene Zugangsdaten führen zur Anmeldung, Parserfehler von Regeln bleiben am Editor. Unbekannte Fehler zeigen zunächst nur ihre erste Meldung. Unter **Technische Details** stehen die technischen Typen und der gesamte Ursachenbaum. Dies gilt für Anfragefehler, Vorgangsfehler und Details von Auflösungsknoten.

## Wiederherstellung {#recovery}

Bei Revisionskonflikt zuerst neu laden, damit Änderungen anderer nicht überschrieben werden. Bei fehlgeschlagenem Vorgang Ursache beheben und fortsetzen. Nach Änderung von Upstream oder Inhaltsbeschränkungen neu starten; fertige gecachte Dateien bleiben wiederverwendbar.

## Inspektion {#inspection}

API-Explorer zeigt modellierte Requests zum Ausprobieren. Explorer erlaubt berechtigten Repository- oder Reflex-Administratoren Dateneinblick jenseits der Verwaltungsseiten. `?action=help` am Maven-Endpunkt erklärt HTTP-Steuerung; der Resolver zeigt Abhängigkeitsgründe.

---

### Verwandte Themen

[Synchronisierung und Übernahme](operations.md) · [Zugriffsregeln](security.md) · [Dateien und Metadaten](parts.md)
