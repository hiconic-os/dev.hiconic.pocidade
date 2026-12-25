<!-- help: operations; revision: 12 -->
# Operácie repozitára

## Synchronizácia {#sync}

Synchronizácia vyžaduje reflexiu artefaktov a súborov upstream. Dáta overuje hashmi inventára alebo HTTP, prípadne checksum súborom. Kontrolné súčty sú virtuálne; podpisy zostávajú skutočnými súbormi. Súčasne sa prenáša najviac päť súborov. Inventár GitHub používa uložené stránky GraphQL s počítadlami.

## Prevzatie {#takeover}

Pred prevzatím presmerujte publikovanie do Pocidade a zastavte upstream. Potrebná je úplná reflexia a záverečné overenie. Repozitár sa zmení na natívny a zachová názov, URL, práva a obsah. Nekompatibilný rozvrh synchronizácie sa vypne.

## Riadenie operácií {#control}

Operáciu otvorte zo zoznamu repozitára alebo globálneho monitora. Vlastná karta ukazuje nemenné vstupy, aktivitu, výber a diagnostiku. Denník obsahuje fázy, počítadlá, priebeh a modelované príčiny. Pauza zachová kontrolné body; zrušenie zastaví novú prácu a dokončí potrebné čistenie. Databázové leases umožňujú pokračovanie medzi reštartmi a replikami. Nové spustenie s rovnakými vstupmi je upraviteľné. Vymazanie histórie nemaže obsah repozitára.

Prerušená operácia pokračuje v tom istom kroku z kontrolného bodu. Výber, zoznamy častí a overené prenosy zostávajú; uložené strany GitHub sa obnovia lokálne bez nového vzdialeného skenovania. Pred pokračovaním zobrazuje skoršie úseky tej istej operácie. Manuálna pauza zostáva. Spustiť znova otvorí novú upraviteľnú operáciu s rovnakými vstupmi. V úzkom okne prepínajte medzi vstupmi a priebehom.

## Vymazanie podľa pravidiel {#delete}

Vymazanie pracuje s miestnym natívnym alebo proxy úložiskom, nie nepriamo s delegates composite alebo základom view. Najprv vypočíta stránkovaný výber a čaká na ručné potvrdenie. Overí práva pre každú verziu a súbor. Zmenené dáta zastavia vykonávanie. Záznamy sa odstránia v dávkach a uvoľnia sa nereferencované dáta; zdieľané zostávajú. Proxy ich môže znova načítať. Výslovne zapnuté plánované vymazanie nečaká na interaktívne potvrdenie.

Uložený výber je kompaktná tabuľka s filtrom a nekonečným stránkovaním. Odkazy otvoria bežné detaily artifactu. Otáznik otvorí dôvody a uložené pravidlo v samostatnom dialógu bez rozbaľovania všetkých riadkov. Prezeranie, filtrovanie a stránkovanie neprepočítava výber na odstránenie.


Čistenie zdroja má vlastnú kartu v proxy repozitári. Odstraňuje vzdialené verzie a ponecháva lokálnu vyrovnávaciu pamäť. Nastavte samostatné správcovské prihlasovacie údaje: údaje na čítanie sa nikdy nepoužívajú na odstránenie. Pre každú vybranú verziu je potrebné aj oprávnenie `deleteUpstream`. Pravidlo vyberá, čo ODSTRÁNIŤ; ochranu vyjadrite vylúčením, napríklad `groupId is "com.example" and not latest("#.#~")`. Rodina vlastného artifact-index je vždy vylúčená.

Ručné spustenie zafixuje výber a čaká na potvrdenie. Pokračovanie výber zachová. GitHub používa úplný katalóg GraphQL a stabilné identifikátory verzií REST. Pocidade deleguje obmedzené presné výbery na idempotentné vzdialené operácie. Všeobecný Maven vyžaduje artifact-index označený ako úplný a HTTP DELETE na adresári verzie; zmeny metadát vyžadujú silné ETag a podmienené zápisy. Nepodporované možnosti spôsobia chybu bez skúšania alternatívneho odstránenia.

Metadáta sa udržiavajú po artefaktoch. GitHub a Pocidade spravujú svoje metadáta Maven; pri všeobecnom Maven sa opravujú zoznamy verzií a kontrolné súčty. Nakonfigurovaný artifact-index dostane záznamy o odstránení. Nedokončené opravy sú uložené a blokujú odstránenie histórie aj ďalšie operácie repozitára až do úspešného pokračovania. Zrušenie zastaví nové odstránenia a dokončí potrebné opravy; pauza alebo vypnutie zachová pokračovanie. Lokálne odstránenie a čistenie zdroja majú samostatné plány. Automatické spustenia nevyžadujú interaktívne potvrdenie.

## Organizácia pracovného priestoru {#workspace}

Spravovať otvorí samostatnú hlavnú kartu repozitára s konfiguráciou, právami, synchronizáciou a vymazaním. Sekcie obsahujú pravidlo, rozvrh a zoznam operácií. Spustiť otvorí konkrétnu stránku a začne prácu; ručné vymazanie stále vyžaduje potvrdenie výberu. Jednorazové spustenie začína vstupmi bez zmeny nastavení. Prázdne pravidlo vyberie všetok zodpovedajúci obsah. Operácie sú globálnym monitorom. Maven a NPM majú oddelené oblasti, bez ďalšieho Overview.

## Rozvrhy a história {#schedule}

Pravidlo volí obsah, rozvrh čas a operácia konkrétne vykonanie. Dialóg podporuje intervaly, denné časy a dni týždňa s pásmom IANA. Vypnutie zachová nastavenia. Zmeškané termíny spôsobia najviac jedno dobehnutie; nedokončená práca odloží štart. Letný čas nespôsobí dvojité spustenie. Vytvorenie a posun rozvrhu sú atómové medzi replikami. Roly autora sú delegované; aktuálne práva sa kontrolujú.

Ručné operácie zostávajú do výslovného odstránenia. Automatické pri vytvorení kopírujú lehoty: 30 dní pre úspech, 90 pre zlyhanie a 30 pre zrušenie. Lehota začína ukončením a zmeny nie sú spätné. Uchovať históriu zabráni vypršaniu. Aktívna, pozastavená práca a nedokončené čistenie sa nikdy neodstránia automaticky. Dávkové čistenie maže iba históriu a kontrolné body.

[Rules](selection-rules.md) · [Parts](parts.md)


Pri lokálnom mazaní v natívnom Maven repozitári možno v nastavení plánovania vybrať aj uložené pravidlo čistenia pre tento repozitár. Výberové pravidlo určuje kandidátov; pravidlo čistenia chráni najnovšie verzie, značky vydaní a nastavené pohľady. Okamžité spustenie použije obe nastavenia, jednorazové mazanie začína nezávisle. Každý plánovaný beh uloží snímku aktuálneho pravidla a nanovo vyhodnotí zdroje ochrany bez interaktívneho potvrdenia. Chýbajúce pravidlo alebo nevyriešený povinný pohľad zastaví čistenie. Používané pravidlá nemožno zmazať ani presunúť na iný cieľ, kým sú priradené k plánu. Existujúce operácie si uchovajú svoje snímky. Chybný plán možno stále vypnúť.

## Import závislostí {#dependency-import}

Vyber zdroj (aj composite), cieľ s úložiskom a terminálne súradnice. Remote pristupuje k upstreamu bez lokálneho úložiska; nové Remote sú dostupné iba administrátorom. Import používa pevný sťahovací priechod ako Jinni, bez redukcie konfliktov classpath. Predvolené runtime zahŕňa compile a runtime, bez voliteľných závislostí. compile pridáva provided; test zahŕňa compile a test. Vybrané rozsahy sa kombinujú. Parents, importované BOM a presmerovania zostávajú zahrnuté, čím sa predchádza neobmedzenému priechodu testovacích a voliteľných integrácií. Inventár zahŕňa štandardné aj voľné názvy; prázdne zoznamy častí zisťujú všetky dostupné časti.

Proces raz vyrieši závislosti a uloží komprimovanú modelovanú analýzu, konkrétne verzie, hash POM a manifest častí. Karty sú Terminals, Solutions, Licencie a Identifikácie častí. Clashes, Unresolved a Incomplete sa zobrazujú iba s položkami. Používatelia licencie alebo časti sa otvoria na karte artefaktov. Odkazy pred dokončením otvárajú zdroj, potom cieľ. Odznaky a filtre obmedzujú zobrazenie; Aktivita zachováva samostatný protokol.

Pred potvrdením možno import zúžiť začiarkavacími políčkami artefaktov a akciou Vylúčiť podstrom. Podstrom sleduje závislosti, parents a imports, takže môže vylúčiť aj spoločné závislosti; upozornenie označuje možnú neúplnosť. Typ ako :jar.sigstore.json možno vylúčiť pre všetky artefakty. POM zostávajú pre vybrané artefakty. Obnoviť výber vráti všetko. Zmeny sa ihneď ukladajú s kontrolou revízie bez nového riešenia rozsahov. Potvrdenie výber uzamkne. Odznaky ukazujú prítomné súbory voči plánovaným pri príprave; prenos ich dostupnosť overí znovu.

Kategórie rozlišujú permisívnu, copyleft, obmedzenú, proprietárnu, neznámu a chýbajúcu licenciu. Najbližšia zdedená deklarácia POM zachováva pôvod; viaceré licencie neznamenajú AND alebo OR. Očakávania žiadajú kontrolu, open source alebo permisívnu licenciu; pochybnosti vyžadujú potvrdenie, nie trvalý zákaz. Nejde o právne schválenie. Chýbajúce údaje zachovávajú dostupné výsledky a Reasons. Existujúce súbory sa preskočia; konfliktné hash a poškodenie zostávajú chybami. Najviac päť častí sa prenáša paralelne s overením. Pokračovanie zachová súbory, verzie a výber. Odstránenie histórie vymaže vlastné analytické zdroje a manifesty, nikdy importované artefakty.


Diagnostika prenosu je na karte Diagnostika operácie: súhrnné časy, stavy HTTP a zdroje kontrolných súčtov. Paralelné a vnorené časy sa prekrývajú. Prázdne verzie zostávajú v upozorneniach výberu; prednačítanie pokračuje, prevzatie zostáva zablokované do vyriešenia.
