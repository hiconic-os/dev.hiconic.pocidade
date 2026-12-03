<!-- help: resolver; revision: 13 -->
# Riešenie závislostí

## Vstupy {#inputs}

Vyberte repozitár, prechod a rozsah. Počiatočné závislosti používajú `groupId:artifactId#version`, aj rozsahy. Ctrl+Medzera ponúkne známe súradnice; šípky a Enter vyberú. Classpath rieši cestu tried; tranzitívny graf poskytne širšiu analýzu.

Tab doplní súradnice po najdlhší spoločný začiatok známych výsledkov. Pri nejednoznačnosti návrhy zostanú otvorené; šípky a Enter vyberú výsledok. Jediný výsledok sa doplní celý. Skrátený zoznam nepreukazuje jednoznačnosť. Otvorenie alebo zatvorenie vetvy zachová existujúce riadky a posun; vytvoria sa len nové viditeľné riadky.

Počas riešenia je aktuálny panel chránený pred kliknutiami a zmenami cez klávesnicu. Indikátor sa zobrazí po jednej sekunde; rýchle požiadavky nespôsobia bliknutie masky.

Rozlíšenie prebieha na pozadí. Po krátkom oneskorení panel zobrazí aktuálnu fázu, počet rozlíšených závislostí a činnosť. Zrušenie rozlíšenia požiada o zastavenie; stav rušenia zostáva až do dokončenia upratovania. Ostatné karty zostávajú dostupné. Skryté karty pozastavia otázky na stav a po výbere ich obnovia. Odkaz označuje beh bez zverejnenia adresy servera.

Graf sa načíta po dokončení. Po dekódovaní v prehliadači sa serverová kópia uvoľní. Pri zlyhaní prenosu alebo potvrdenia overené otázky obnovujú krátke uchovanie po nečinnosti. Opustený výsledok automaticky vyprší, bežne po 60 sekundách. Po reštarte, vypršaní alebo uvoľnení treba nové rozlíšenie; repozitár a počiatočné závislosti zostávajú v odkaze. Synchrónne API zostáva dostupné.

Každá karta riešenia má vlastný scope aktuálnosti repozitára. Prvé riešenie ho otvorí; ďalšie ho používajú aj pri iných termináloch alebo voľbách. **Obnoviť stav repozitára** otvorí nový scope a znovu rieši s aktuálnymi vstupmi. Zmena repozitára zahodí scope karty. Ostatné karty sú nezávislé; analytické podkarty používajú načítaný graf. Zobrazený čas označuje získanie stavu. Ide o kontext aktuálnosti/cache, nie nemenný snímok databázy.

Životnosť scope je oddelená od aktuálnosti repozitára. Kým sú táto karta a stránka prehliadača viditeľné, heartbeaty predlžujú platnosť pred vypršaním, zvyčajne po piatich minútach. Predĺženie neobnovuje metadáta, čas získania stavu ani skompilovanú cache. Skryté karty pozastavia heartbeaty. Ak scope vyprší alebo je neplatný, ďalšie riešenie automaticky otvorí nový; akcia sa preto nezablokuje. Scope odmietnutý serverom sa raz skúsi s novým scope. **Obnoviť stav repozitára** naďalej vynúti okamžitú obnovu a nové riešenie.

Vek sa meria od poslednej skutočnej obnovy: zelená do jednej minúty, žltá od jednej, oranžová od piatich a červená od pätnástich. Vek je uvedený aj textom. Heartbeaty ho nevynulujú. Farby označujú vek, nie snímok databázy ani záruku, že iní klienti nezmenili údaje.

Dopĺňanie súradníc je teraz štrukturálne. Napíšte `com` a stlačte Tab na rozšírenie spoločného prefixu skupín; vyberte skupinu končiacu `:` na prechod k artefaktom. Návrhy artefaktov končia `#`, potom sa ponúkajú verzie. Možno zadať aj časť názvu bez skupiny. Tab dopĺňa po ďalšiu nejednoznačnosť bez svojvoľného výberu. Šípky a Enter alebo kliknutie vyberajú výslovne. Tab automaticky prechádza cez `:` a `#` a pokračuje cez všetky jednoznačné úrovne. Zastaví sa len tam, kde sa kandidáti líšia, aj vnútri názvu alebo verzie. Jediná úplná súradnica sa doplní celá. Ctrl+Space zobrazí skupiny aj v prázdnom poli. Escape návrhy zatvorí; Tab potom môže normálne presunúť fokus. Ponúkajú sa len známe povolené údaje, nie celý upstream katalóg. Spoločný prefix zahŕňa všetkých viditeľných kandidátov, aj keď sa v ponuke zobrazí iba dvanásť.

Úzke polia mimo úprav uprednostňujú zobrazenie artefaktu a verzie. Úplná súradnica zostáva skutočnou hodnotou poľa aj pomocným textom; výber a kopírovanie zachovajú celý text. Počas úprav Home, End a vodorovné posúvanie fungujú bežne. Doplnenie umiestni kurzor za vložený text. Možno dopĺňať aj časť názvu bez skupiny, ale nejednoznačnosť treba spresniť alebo výslovne vybrať.

Názov a pomoc sú v jemne orámovanom paneli ovládania. Oddeľovač medzi ovládaním a výsledkom potiahnite alebo použite Vľavo/Vpravo, Home a End, keď má fokus. Šírka sa zapamätá. Formulár, protokol a strom majú vlastné posúvanie.

Informačná akcia pri uzle otvorí podrobnosti v dialógu. Escape alebo Zavrieť vráti zobrazenie do stromu; samotný výber riadka podrobnosti neotvorí. Protokol si zachová miesto v ovládacom paneli. Aj deliacu lištu medzi hlavným menu a pracovnou plochou možno ovládať myšou alebo klávesnicou a jej šírka sa uloží.

Ikona panela pri názve skryje ovládanie a protokol, takže graf využije celú šírku. Ikona v hlavičke výsledku ich obnoví. Vstupy, šírka, priebeh aj rozbalené uzly sa zachovajú; nové riešenie sa nespustí.

## Možnosti grafu {#graph}

Odznaky nezávisle zapínajú závislosti, závislé uzly, rodičov a importy. Posledné dva sú bežne vypnuté. Závislé uzly pochádzajú z načítaného výsledku, nie celého servera. Karta uzla mení začiatok bez nového riešenia.

## Možnosti zobrazenia {#display}

Stĺpec závislosti, groupId a scope sú predvolene vypnuté. Podrobnosti možno zapnúť podľa potreby. Skupiny sa naďalej zobrazujú automaticky na rozlíšenie identít alebo vysvetlenie presmerovania.

Stĺpec artefaktu ukazuje riešenie; voliteľná závislosť požadovanú verziu a rozdiely identity. groupId možno skryť okrem rozlíšenia. Zmeny zobrazenia zachovajú rozbalenie; odobratie typov väzieb zbalí strom na počiatočné uzly.

## Filtrovanie riešenia {#filter}

Každá analýza s viacerými počiatočnými položkami má vlastný lokálny filter vrátane terminálov, výsledkov a konfliktov. Pohľad s jediným koreňom nepotrebuje filter zoznamu. Počítadlo ukazuje zodpovedajúce / všetky korene; rozbalené vzťahy zostávajú úplné. Každá karta zachováva svoj dotaz. Riadok metadát zobrazuje sekundy, potom minúty, po hodine čas a po dni dátum aj čas. Farba označuje vek poslednej skutočnej obnovy; presný okamih je v pomocnom texte.

- Bežný text, napríklad `core`, hľadá v groupId, artifactId a verzii bez rozlišovania veľkosti písmen.
- Skratky CamelCase zodpovedajú častiam názvu: `GCA` nájde `gm-core-api`, `RMo` nájde `resource-model`. Každé veľké písmeno začína ďalšiu časť oddelenú spojovníkom podľa myšlienky quick-importu Eclipse.
- `*` znamená ľubovoľný počet znakov, `?` jeden znak. Vzory pokrývajú celé pole: `*core*`, `com.braintribe.*:GCA#2.*`.
- `group:artifact#version` obmedzuje polia samostatne. Prázdne polia neobmedzujú: `:GCA`, `#2.*`, `com.braintribe.gm:`. Bežný text v poli hľadá podreťazec; zástupné znaky a CamelCase platia podľa pravidiel vyššie.
- Všetky výrazy oddelené medzerami musia zodpovedať: `braintribe core #2.*`.
- Jednoduché úvodzovky vyžadujú presnú hodnotu poľa: `'gm-core-api'`.
- Escape alebo tlačidlo vymazania odstráni filter. Voľby grafu a rozbalené vetvy zostanú zachované.

Panel priebehu má stabilnú veľkosť a vlastné posúvanie. Sleduje nové záznamy, kým je **Zámok posúvania** vypnutý; odomknutie zobrazí najnovší záznam. Celkové trvanie aj trvanie krokov sa počas behu aktualizujú a po dokončení zostanú pevné. Dopĺňanie cez Tab počká aj na prebiehajúce vyhľadanie súradníc; druhé stlačenie netreba.

Dokončené kroky zobrazujú iba názov, stav a trvanie. Pomocný text kroku obsahuje počítadlá a poslednú konkrétnu závislosť; aktívny priebeh zostáva viditeľný. Analytické karty sa vytvoria pri prvom otvorení a potom sa zachovajú vrátane filtrov, volieb, rozbalených vetiev a posúvania bez nového riešenia.

---

### Súvisiace témy

[Vyhľadávanie artefaktov](search.md) · [Súbory a metadáta](parts.md) · [Riešenie problémov](diagnostics.md)
