<!-- help: security; revision: 1 -->
# Prístupové pravidlá

## Vyhodnocovanie pravidiel {#evaluation}

Pravidlá idú zhora nadol: globálne, potom pravidlá repozitára. Rozhoduje posledná zhoda; zákaz ani špecifickosť nemajú prioritu. Bez zhody je prístup zamietnutý. Poradie meňte ťahaním alebo šípkami.

## Príjemcovia {#audience}

Pravidlo môže uvádzať viac rolí; stačí jedna. Všetci zahŕňa anonymných používateľov a umožňuje verejné prehliadanie alebo sťahovanie. Technické identifikátory rolí sa neprekladajú.

## Akcie {#actions}

Vyberte povolené alebo zakázané operácie spolu s obsahom. Čítanie a publikovanie majú oddelené práva. Verejný Maven endpoint neotvára správu. Odmietnutia vracajú modelované dôvody.

Sekvencie sa vyhodnocujú v poradí vrátane vnorených sekvencií a odkazov. Nezodpovedajúce pravidlo nerozhoduje. Rozhoduje posledné zodpovedajúce pravidlo, pokiaľ terminálne pravidlo nezastaví celé vyhodnotenie. Pomenované politiky možno odkazovať alebo kopírovať; vnútorné odkazy zostávajú odkazmi. Šablóny sú upraviteľné východiská, nie synchronizované záznamy. Podmienky používajú spoločný jazyk výberu súradníc a častí. `latest` a `requiredByViews` nie sú pre prístup dostupné. Pred uložením overte rozhodnutia.

Delegované čítanie vyžaduje súhlas zdroja pre konkrétneho odberateľa a zapnutie pri delegate composite alebo základe view. Platí len pre prehliadanie a sťahovanie, nie publikovanie, mazanie alebo správu. Súhlas sa automaticky neprenáša na ďalšie delegate.

**Kde sa spravuje prístup?** Globálne pravidlá sa automaticky vyhodnocujú pred pravidlami každého repozitára. Knižnica obsahuje len znovupoužiteľné bloky: uloženie neaktivuje oprávnenia. Bez repozitára je blok dostupný všade, s repozitárom len v ňom. Odkazy zostávajú prepojené, kópie sú nezávislé. Pomenované skupiny zachovávajú poradie vyhodnotenia; prázdne nemajú účinok. Šablóna „Povoliť všetko“ povoľuje aj anonymné publikovanie, mazanie a správu. Neukončuje vyhodnotenie: neskoršie pravidlá ju môžu prepísať. Publikovanie zahŕňa nahrávanie častí artefaktov.

Knižnica rozlišuje **Uložené bloky** a **Dodané príklady** podľa použitia, nie uloženia. Na uložené pravidlá a skupiny možno odkazovať alebo ich kopírovať; príklady sú základom kópií. Výber najprv ukáže náhľad bez úprav. Nové pravidlo a Nová skupina otvoria rôzne editory. Samostatné pravidlo má vlastný formulár bez umelej skupiny. Úprava podradeného pravidla otvorí ďalšiu úroveň: Použiť prenesie zmeny do konceptu skupiny, Zrušiť ich zahodí. Prispôsobenie kópie nemení uložený blok. Na neuloženú kópiu nemožno odkazovať.

---

### Súvisiace témy

[Filtre obsahu](filters.md) · [Repozitáre](repositories.md) · [Riešenie problémov](diagnostics.md)
