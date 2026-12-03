<!-- help: repositories; revision: 4 -->
# Repozitáre

## Typy repozitárov {#types}

Natívne repozitáre ukladajú súbory. Proxy prijímajú aj nahrávanie a dopĺňajú chýbajúce súbory. Zložené delegujú podľa poradia; pohľady obmedzujú základ. Vnáranie je povolené, cykly nie.

## Konfigurácia {#configure}

Zadajte stabilný názov, vyberte typ a uložte. Konfigurácia a práva majú samostatné karty. Ukladanie je mimo posúvania editora. Údaje zdroja sa spravujú oddelene a ukladajú ihneď.

**Použiť lokálnu súborovú vyrovnávaciu pamäť** ukladá obsah na každej replike nezávisle od úložiska. Platí nastavenie fyzického repozitára, ktorý obsah vlastní; zložené repozitáre a pohľady používajú toto nastavenie. Zmeny treba uložiť. Kapacita, adresár a súbežné prístupy sa konfigurujú v aplikácii. Obsah sa pred uložením overí; úplné súbory môžu prežiť reštart. Bez vyrovnávacej pamäte sa obsah streamuje priamo z úložiska s rovnakým limitom prístupu.

Vyrovnávacia pamäť počíta zásahy aj nenájdené položky v obmedzenej štatistike v pamäti, ktorá postupne stráca váhu. Prvý prístup sa neukladá. Opakovane používaný obsah sa môže zapisovať počas sťahovania bez úplného predbežného kopírovania. Nahradenie vyžaduje zreteľne vyšší úžitok. Aktívne sťahovania a rezervované zápisy sa počítajú do limitu. Bez miesta alebo pri chybe sa obsah ďalej dodáva z úložiska. Rozsahové požiadavky zostávajú čiastočné.

## Odstrániť {#delete}

Odstránenie vyžaduje prázdny repozitár bez odkazov z iných repozitárov. Odmietnutie sa zobrazí ako oznámenie s dôvodom v denníku. Automatické plánované čistenie tu zatiaľ nie je.

Repozitáre vytvárajte akciou na karte Repozitáre. **Spravovať** otvorí konfiguráciu, prístup a synchronizáciu. Stav uloženia sa týka konfigurácie a prístupu; prihlasovacie údaje a pravidlo synchronizácie sa ukladajú ihneď a samostatne. Zatvorenie nezmeneného formulára nepotrebuje potvrdenie; zahodenie zmien áno.

---

### Súvisiace témy

[Proxy repozitáre](proxy.md) · [Zložené repozitáre](composite.md) · [Prístupové pravidlá](security.md)

## Pamäťové vyrovnávacie pamäte {#caches}

Vyrovnávacie pamäte uchovávajú štruktúry repozitárov a spracované dokumenty; trvalé úložisko zostáva rozhodujúce. Predvolené je načítavanie podľa potreby. Správca môže vyprázdniť jeden repozitár s delegátmi alebo všetky. Voľba replík upozorní ďalšie inštancie aplikácie. Zdieľané spracované dokumenty ovplyvňujú všetky repozitáre a odstránia sa iba na požiadanie. Po ručnom vyprázdnení sa obnoví lokálny stav rozsahov riešenia. Konfigurácia umožňuje vypnuté, priebežné, štruktúrne alebo úplné prednačítanie s obmedzenou kapacitou.
