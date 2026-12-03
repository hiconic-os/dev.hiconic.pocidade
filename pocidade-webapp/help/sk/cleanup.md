<!-- help: cleanup; revision: 1 -->
# Náhľad čistenia

## Pravidlá čistenia {#rules}

Uložte pomenované pravidlo pre jeden natívny repozitár Maven. Polia skupiny a artefaktu používajú regulárne výrazy na celé pole; prázdne polia zahŕňajú všetko. Rozsah verzií obmedzuje kandidátov. Ochrana najnovšej verzie zohľadňuje každý hlavný alebo vedľajší rad vrátane verzií mimo rozsahu. Minimálny vek vychádza z najnovšieho známeho nahrania časti. Nedokončené publikácie a vybrané značky vydania zostávajú chránené.

## Zdroje ochrany {#sources}

Súvisiace pohľady sa zisťujú z grafu repozitárov. Vyberte vydanie, vývoj alebo všetky kvality; pohľady bez deklarovanej kvality zostávajú pre istotu zahrnuté. Výslovne vybrané repozitáre pridávajú ochranu. Historické artefakty pohľadov možno zadať so základom, závislosťami, kvalitou a mapovaním bez nového koncového bodu. Potrebné pohľady sa znovu vyriešia. Definície, zámky a účinné filtre chránia fyzické verzie. Chyba zdroja označí inak nechránené verzie za neurčené.

## Výsledky {#results}

Len náhľad: žiadne artefakty ani súbory sa neodstraňujú. Každý beh otvorí kartu a uloží nemennú snímku s pravidlom a dôvodmi ochrany. Filtrujte podľa rozhodnutia alebo súradníc, zoraďte a načítajte ďalšie stránky. Vyberte riadok a zobrazte vysvetlenie; odkazy otvárajú bežné karty artefaktov. Odkazovaná veľkosť nepredstavuje uvoľnené miesto, pretože obsah môže byť zdieľaný. Čítanie je stránkované a náhľad povoľuje najviac 10 000 vybraných verzií. Pri väčšom objeme zúžte pravidlo. Plánovanie a odstraňovanie zatiaľ nie sú dostupné.

---

[Pohľady repozitára](views.md) · [Repozitáre](repositories.md)
