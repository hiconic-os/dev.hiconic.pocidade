<!-- help: proxy; revision: 4 -->
# Proxy repozitáre

## URL zdroja {#upstream}

Zadajte koreňové URL Maven, nie súbor artefaktu. Chýbajúce súbory sa načítajú a uložia na požiadanie. Vyhľadávanie pozná cache a lokálne nahrané dáta, nie všetky neznáme súbory zdroja.

Vyberte **Prístup k upstreamu** nezávisle od zdroja zmien. **Maven HTTP** používa štandardný prístup Maven. **GitHub Packages** umožňuje čítanie katalógu cez API GitHub; vlastník a repozitár musia zodpovedať URL Maven. **Pocidade API** vyžaduje koncový bod API a názov repozitára. Zdroj zmien určuje aktualizáciu, nie dostupné API poskytovateľa. Existujúce konfigurácie sa migrujú; pri vytváraní proxy URL GitHub navrhne príslušný typ prístupu.

## Prihlasovacie údaje zdroja {#credentials}

Pri vytváraní proxy môžete zapnúť prihlasovacie údaje a zadať používateľa a heslo alebo token. Jedno uloženie vytvorí repozitár aj údaje atomicky. API nikdy nevracia heslá. Pre existujúci proxy použite samostatný dôverný dialóg; prázdna náhrada zachová tajomstvo. Pri zmene existujúceho natívneho repozitára najprv uložte novú povahu.

## Zdroj zmien {#freshness}

Prístup Pocidade automaticky používa API kurzora. Iné zdroje používajú artifact-index alebo okná obnovovania. Čiastočný index hlási zmeny bez vylúčenia chýbajúcich záznamov. Zapečatené metadáta sa bežne neobnovujú.

Úplný artifact-index automaticky určuje príslušnosť k repozitáru: chýbajúce artefakty sa z daného zdroja nežiadajú. Lokálne publikácie zostávajú dostupné. Čiastočný index označte ako index iba so zmenami; nesmie vylučovať neznáme artefakty. Explicitné filtre môžu príslušnosť ďalej obmedziť.

---

### Súvisiace témy

[Synchronizácia a prevzatie](operations.md) · [Filtre obsahu](filters.md) · [Prístup Maven cez HTTP](maven.md)
