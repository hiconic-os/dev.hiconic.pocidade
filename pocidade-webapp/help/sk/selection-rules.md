<!-- help: selection-rules; revision: 2 -->
# Pravidlá výberu

## Správa pravidiel {#manage}

Pomenované pravidlá spravujte na karte. Dialóg výberu používa rovnaký editor a umožňuje vytvárať pravidlá. Kľúč, názov a opis vysvetľujú pravidlo. Pred výberom uložte; pre nezávislý variant vytvorte kópiu.

## Rozsah pravidla {#scope}

Pravidlo je globálne alebo patrí repozitáru. Lokálne pravidlá odkazujú na globálne a pravidlá rovnakého repozitára. Globálne odkazujú na globálne. Repozitár vyhodnotenia sa vyberá samostatne. Pre iný rozsah vytvorte kópiu.

## Výraz {#expressions}

Použite and, or, not a zátvorky. Polia sú groupId, artifactId a version. Text porovnávajte cez is alebo matches, verzie cez in. groupId matches "foo.bar.*" vyberá priame podskupiny, "foo.bar.**" aj hlbšie. Samotná foo.bar je vylúčená. latest("#.#~") vyberá najnovšiu verziu pre každý vedľajší interval a artefakt. latest("1.1~") a latest("[1.0,2.0)") používajú konkrétne intervaly. Vzory kvalifikátorov zatiaľ nie sú definované.

## Odkazy na pravidlá {#references}

Odkazy: @name, @global/name, @repo/name. Nejednoznačné názvy sú odmietnuté. Odkazy používajú stabilné identity a prežijú premenovanie. Cykly a odstránenie odkazovaných pravidiel sú zakázané. Karta použitia ukazuje priame uložené odkazy.

## Náhľad {#preview}

Náhľad používa známe verzie. Všetky operandy pracujú s rovnakým inventárom; podmienky verzií nemenia víťazov latest. requiredByViews potvrdzuje kandidátov cez repositoryview.yaml a môže načítať definície. Vyberá zodpovedajúce známe verzie a odkazy na definície. Nejde o úplný inventár zdroja ani import.

Kandidáti `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` sa vyberajú nezávisle z celého inventára. Deskriptor potvrdzuje typ; kvalita povoľuje `any`, `release` alebo `development`. Definície a závislosti pohľadov sa vyhodnocujú bez bežných filtrov obsahu. Až potom sa výsledok spojí s vonkajším pravidlom, napríklad `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. Výber zahŕňa najnovšiu verziu každej minor línie a verzie požadované vydaniami v danej skupine.

---

[Náhľad čistenia](cleanup.md) · [Pohľady repozitára](views.md)

`requiredByViews(...)` zahŕňa samotné artefakty pohľadov, ich tranzitívne definície a deskriptory parent/BOM potrebné na ich zostavenie, ako aj verzie vybrané filtrami. Nie je potrebné vytvoriť repozitár pohľadu. Pravidlo mazania `not requiredByViews(artifactId matches "*-release", quality: "release")` preto zachová tieto pohľady vydaní spolu s ich obsahom. Vonkajšie logické podmienky stále platia; ochrana značiek vydaní je samostatné nastavenie.
