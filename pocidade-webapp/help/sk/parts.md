<!-- help: parts; revision: 1 -->
# Súbory a metadáta

## Súbory {#files}

Verzia zobrazuje časti v tabuľke; prirodzené poradie dá POM prvý. Klasifikátor a typ predstavujú aj neštandardné názvy, vizuálne odlíšené. Výber riadka zobrazí podrobnosti. Bežné odkazy sťahujú súbor.

## Náhľad {#preview}

Náhľady zahŕňajú zvýraznené XML. ZIP a JAR zobrazujú položky archívu; podporované texty možno prezrieť alebo samostatne stiahnuť. Binárne položky treba stiahnuť. Veľké náhľady a inventáre môžu byť skrátené s upozornením.

## Kontrolné súčty {#checksums}

Kontrolné súčty sú v podrobnostiach. Súbory MD5, SHA-1, SHA-256 a SHA-512 sa generujú z uložených hashov bez duplikátov. Nahrané súčty overujú základný obsah. Podpisy `.asc` sú samostatné súbory.

## Metadáta Maven {#metadata}

Vyberte artefakt bez verzie pre prvé `maven-metadata.xml`. Metadáta verzie sú medzi jej súbormi. Pocidade ich udržiava a zahŕňa nahrané príspevky; zložené spájajú delegátov. Metadáta sú meniteľné a majú inú cache než nemenné časti.

---

### Súvisiace témy

[Vyhľadávanie artefaktov](search.md) · [Prístup Maven cez HTTP](maven.md) · [Riešenie závislostí](resolver.md)
