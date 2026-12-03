<!-- help: filters; revision: 2 -->
# Artifact-Filter

## Koordinatenabgleich {#coordinates}

Ein Artifact-Filter beschränkt die Zuständigkeit eines Proxy- oder Remote-Repos. Er beschränkt keine Uploads und gewährt keine Rechte. Native Repos kennen ihre Zugehörigkeit durch ihren Inhalt. Leer bedeutet uneingeschränkte Zuständigkeit.

## Filtergruppen {#groups}

Verwende die gemeinsame Regelsprache: Koordinatenvergleiche, and, or, not und @Regelreferenzen. Referenzen werden beim Speichern des Repos eingefroren. latest und requiredByViews sind hier nicht zulässig.

## Beispiele {#examples}

groupId matches "com.aspose.**" erfasst Untergruppen; groupId is "com.aspose" ergänzt die Wurzel. version in "[1.0,2.0)" beschränkt Versionen. Fehlende Koordinaten bleiben bis zu ihrer Ermittlung unentschieden.

---

[←](start.md) · [↔](repositories.md)
