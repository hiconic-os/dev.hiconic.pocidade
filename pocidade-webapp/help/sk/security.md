<!-- help: security; revision: 1 -->
# Prístupové pravidlá

## Vyhodnocovanie pravidiel {#evaluation}

Vyhodnocujú sa iba pravidlá výslovne nastavené na repozitári, zhora nadol. Rozhoduje posledná zhoda; zákaz ani špecifickosť nemajú automatickú prednosť. Bez zhody je prístup zamietnutý.

Používatelia s nastavenou administrátorskou rolou môžu tieto nastavenia vždy opraviť. Prístup k obsahu a operácie stále vyžadujú príslušné pravidlá.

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

Roly vyberajte z aktívneho katalógu platformy s vyhľadávaním a stránkovaním. Server väzby pri ukladaní opäť overí. Ručné zadanie vyžaduje potvrdenie upozornenia: názov nie je overený a po neskoršom zavedení roly môže udeliť prístup. Rola sa nevytvorí. Ručné štítky zostanú označené; výber známej roly väzbu overí. Odstránené roly sa zobrazia ako neznáme. Staré voľné priradenia sa jednorazovo označia ako ručné. Ide o overenie názvu medzi oddelenými úložiskami, nie o cudzí kľúč ani automatické premenovanie.
