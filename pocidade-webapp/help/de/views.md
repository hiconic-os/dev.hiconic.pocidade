<!-- help: views; revision: 1 -->
# Repository-Sichten

## View-Abhängigkeiten {#definition}

Eine View verwendet ein Basis-Repository und Abhängigkeiten auf View-Artifacts. Completion bietet bekannte Views. Definitionen werden über die Basis ohne Inhaltsfilter aufgelöst, mit geltenden Zugriffsrechten. Qualität explizit als Release, Entwicklung oder beliebig wählen, nicht aus Namen ableiten.

## Aktualisieren {#refresh}

Dynamische Definitionen werden bei neuem Resolution-Scope und manuellem Aktualisieren geprüft. Ungescopte Clients nutzen ein festes Zeitfenster, das Anfragen nicht verlängern. Aktualisieren und prüfen zeigt View-Artifacts und Schutzreferenzen zur Inspektion.

## Aktueller Umfang {#status}

Views beschränken Versionen in Metadaten und direkten Artifact-Zugriff, auch für normale Maven-Clients. Verschachtelte Views und Verbünde sind ohne Zyklen möglich. Inspektionsreferenzen sind Grundlage für Cleanup; ein geplanter Cleanup-Dienst ist damit noch nicht verfügbar.

---

### Verwandte Themen

[Verbund-Repositories](composite.md) · [Abhängigkeitsauflösung](resolver.md) · [Synchronisierung und Übernahme](operations.md)
