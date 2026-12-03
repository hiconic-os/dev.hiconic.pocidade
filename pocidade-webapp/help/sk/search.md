<!-- help: search; revision: 5 -->
# Vyhľadávanie artefaktov

## Hľadať {#query}

Filtre sú vľavo a výsledky vpravo, rovnako ako v resolveri. Potiahnutím oddeľovača zmeníte veľkosť panelov. Ovládací panel môžete skryť; filtre a výsledky zostanú zachované. Každý panel sa posúva samostatne.

Hľadajte skupinu, artefakt alebo verziu, prípadne v jednom repozitári. Výsledky rešpektujú práva. Proxy pozná cache a lokálne nahrané dáta, nie celý neznámy zdroj.

## Výber repozitára {#repositories}

Polia repozitára podporujú aj písanie s návrhmi názvov. Tab alebo Enter doplní jednoznačnú predponu; neúplná stránka výsledkov nikdy neznamená jednoznačnosť. Konkrétny výber prijíma iba známe repozitáre vhodného typu. Dialóg výberu umožňuje filtrovať a posúvať dlhšie zoznamy. Filter vyhľadávania prijíma aj voľné vzory.

Prázdny filter prehľadá všetky uložené repozitáre. Zadajte presný názov alebo vzor celého názvu: * znamená ľubovoľnú postupnosť a ? jeden znak. Výber vedľa poľa ponúka existujúce Maven repozitáre. Dialóg filtruje podľa časti názvu alebo vzoru a pri posúvaní načítava ďalšie strany. Výber zmení iba pole; Hľadať filter použije. Escape alebo Zrušiť zachová pôvodný vstup. Práva platia pre každý výsledok a pohľady zachovávajú obmedzenia verzií.

## Uložené pravidlá vyhľadávania {#rules}

Vyberte uložené pravidlo vo formulári a použite Hľadať. Spoločný dialóg umožňuje aj vytváranie a úpravy; bez pravidla filter odstráni. Pravidlo zostáva v URL aj pri zmene zobrazenia. Používa viditeľné lokálne známe verzie; latest sa vyhodnocuje pred textom a filtrami súradníc. Lokálne pravidlo vyberá svoj repozitár. Pravidlá založené na pohľadoch vyžadujú konkrétny repozitár. Pravidlá vyhľadávania neudeľujú prístupové práva.

## Výsledky {#results}

Vyberte zoskupené artefakty s verziami alebo riadok pre každú verziu. Posúvanie načíta ďalšie stránky. Artefakt bez verzie zobrazí metadáta; konkrétna verzia otvorí súbory. Hlavičky menia zoradenie.

## Karty pracovného priestoru {#tabs}

+ vedľa vyhľadávania Maven otvorí nezávislé vyhľadávanie. Odkazy artefaktov a riešenia otvoria ďalšie karty so zachovaním výsledkov. Rozdeľovač upraví výsledky a podrobnosti bez posúvania kariet.

---

### Súvisiace témy

[Súbory a metadáta](parts.md) · [Riešenie závislostí](resolver.md)
