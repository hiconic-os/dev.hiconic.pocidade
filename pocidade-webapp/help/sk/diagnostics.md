<!-- help: diagnostics; revision: 2 -->
# Riešenie problémov

## Oznámenia a dôvody {#reasons}

Chyby vytvárajú oznámenia. Denník ukáže posledných 100 z návštevy aj s technickými dôvodmi. Chýbajúce údaje alebo práva správy vedú na prihlásenie bez zobrazenia aplikácie.

Známe chyby dostanú zrozumiteľnú správu alebo osobitné spracovanie: vypršané prihlasovacie údaje vedú k prihláseniu, chyby syntaxe pravidiel zostávajú v editore. Neznáme chyby najprv zobrazia iba prvú správu. Technické podrobnosti ukážu typy a celý strom príčin. Platí to pre požiadavky, operácie a uzly riešenia.

## Obnovenie {#recovery}

Pri konflikte revízie najprv obnovte dáta, aby ste neprepísali zmeny iného správcu. Pri zlyhaní operácie odstráňte príčinu a pokračujte. Po zmene zdroja alebo obmedzení spustite novú operáciu; cache zostáva použiteľná.

## Kontrola {#inspection}

API Explorer ponúka modelované požiadavky na skúšanie. Explorer umožňuje oprávneným správcom prezerať uložené dáta nad rámec obrazoviek. `?action=help` na Maven vysvetlí HTTP ovládanie; riešiteľ analyzuje závislosti.

---

### Súvisiace témy

[Synchronizácia a prevzatie](operations.md) · [Prístupové pravidlá](security.md) · [Súbory a metadáta](parts.md)
