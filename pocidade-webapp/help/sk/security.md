<!-- help: security; revision: 1 -->
# Prístupové pravidlá

## Vyhodnocovanie pravidiel {#evaluation}

Pravidlá idú zhora nadol: globálne, potom pravidlá repozitára. Rozhoduje posledná zhoda; zákaz ani špecifickosť nemajú prioritu. Bez zhody je prístup zamietnutý. Poradie meňte ťahaním alebo šípkami.

## Príjemcovia {#audience}

Pravidlo môže uvádzať viac rolí; stačí jedna. Všetci zahŕňa anonymných používateľov a umožňuje verejné prehliadanie alebo sťahovanie. Technické identifikátory rolí sa neprekladajú.

## Akcie {#actions}

Vyberte povolené alebo zakázané operácie spolu s obsahom. Čítanie a publikovanie majú oddelené práva. Verejný Maven endpoint neotvára správu. Odmietnutia vracajú modelované dôvody.

---

### Súvisiace témy

[Filtre obsahu](filters.md) · [Repozitáre](repositories.md) · [Riešenie problémov](diagnostics.md)
