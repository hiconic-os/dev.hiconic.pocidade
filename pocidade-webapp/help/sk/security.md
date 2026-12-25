<!-- help: security; revision: 1 -->
# Prístupové pravidlá

## Vyhodnocovanie pravidiel {#evaluation}

Vyhodnocujú sa iba pravidlá výslovne nastavené na repozitári, zhora nadol. Rozhoduje posledná zhoda; zákaz ani špecifickosť nemajú automatickú prednosť. Bez zhody je prístup zamietnutý.

Administrátori repozitárov platformy môžu túto konfiguráciu vždy opraviť. Prístup k obsahu a operácie stále vyžadujú príslušné pravidlá.

## Príjemcovia {#audience}

Pravidlo môže uvádzať viac rolí; stačí jedna. Všetci zahŕňa anonymných používateľov a umožňuje verejné prehliadanie alebo sťahovanie. Technické identifikátory rolí sa neprekladajú.

## Akcie {#actions}

Vyberte povolené alebo zakázané operácie spolu s obsahom. Čítanie a publikovanie majú oddelené práva. Verejný Maven endpoint neotvára správu. Odmietnutia vracajú modelované dôvody.

Skupiny sa vyhodnocujú v poradí vrátane vnorených skupín a odkazov. Nezodpovedajúce pravidlo nerozhoduje. Zodpovedajúce terminálne pravidlo ukončí celé vyhodnotenie. Podmienky používajú spoločný jazyk výberu s priamym porovnaním súradníc a častí; `latest` a `requiredByViews` nie sú dostupné. Kontrola prístupu vysvetlí rozhodnutia pred uložením.

Delegované čítanie vyžaduje súhlas zdroja pre konkrétneho odberateľa a zapnutie pri delegate composite alebo základe view. Platí len pre prehliadanie a sťahovanie, nie publikovanie, mazanie alebo správu. Súhlas sa automaticky neprenáša na ďalšie delegate.

**Knižnica a zostavenie:** Bez zodpovedajúceho pravidla je prístup zamietnutý. Zdieľané skupiny platia len pri výslovnom odkaze. Prázdny rozsah znamená dostupnosť všade, nie automatické použitie. Pridanie otvorí jeden dialóg so zásobníkom stránok a navigačnou cestou. Výber priamo ponúka nové pravidlá, skupiny, príklady a uložené bloky spolu. Uložené bloky sa vkladajú ako odkazy, príklady ako nezávislé kópie. Nové pravidlá a skupiny sú najprv lokálne koncepty. Skupina môže znova otvoriť výber v rovnakom dialógu. Návrat po potvrdení zahodí len opustené koncepty a zachová nadradenú stránku. Uložiť kópiu do knižnice vytvorí znovupoužiteľný blok, lokálne pravidlo zostane nezávislé. Povoliť všetko povoľuje aj anonymné publikovanie, mazanie a správu bez ukončenia vyhodnotenia.

Otvorená skupina už tvorí kontext stránky a nezobrazuje sa znova ako koreň. Platí to aj pre pravidlá repozitára. Zoznam začína jej členmi. Pridať pravidlo smeruje vždy do otvorenej skupiny nezávisle od výberu. Pre pridanie do podskupiny ju najprv otvorte na úpravu.

---

### Súvisiace témy

[Filtre obsahu](filters.md) · [Repozitáre](repositories.md) · [Riešenie problémov](diagnostics.md)

Roly sa spravujú jednotlivo ako odstrániteľné štítky. Pridajte jeden názov; Enter potvrdí a Escape zruší vstup. Duplicity sa zlúčia. Neoveruje sa záväzný katalóg rolí: názov sa musí zhodovať s rolou používateľa.
