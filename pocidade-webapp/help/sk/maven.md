<!-- help: maven; revision: 1 -->
# Prístup Maven cez HTTP

## URL repozitárov {#urls}

Koreň Maven je bežne `/maven/<repository>/`, podľa konfigurácie nasadenia. Odkaz Prehliadať ukáže skutočné URL. API správy je oddelene na `/api/v1/pocidade`; webová aplikácia používa Web-RPC.

## Prehliadanie adresárov {#browsing}

Adresáre poskytujú HTML s klikateľnými súradnicami. JSON alebo YAML žiadajte cez Accept alebo `?accept=application/json`. `?action=help` opisuje parametre a metódy. Archívy používajú `action=archive`; bežný klik sťahuje.

## Sťahovanie a publikovanie {#downloads}

GET sťahuje, HEAD vracia hlavičky, PUT publikuje do zapisovateľných natívnych alebo proxy repozitárov a OPTIONS vypíše metódy. POST a DELETE vracajú 405; odstránenie je cez API správy. Sťahovanie obsahuje dostupné hashe a cache hlavičky. Metadáta majú kratšiu aktuálnosť než nemenné súbory.

Sťahovanie oznamuje `Accept-Ranges: bytes`. GET prijíma jeden rozsah: `Range: bytes=0-1023`, `bytes=1024-` alebo `bytes=-1024`. Úspech vráti 206 s Content-Range a Content-Length; nesplniteľný rozsah vráti 416, `Content-Range: bytes */size` a Reason InvalidArgument. HEAD ignoruje Range. If-Range prijme zhodný silný ETag; inak vráti celý súbor s 200. Dátumy platia len pre nemenné súbory. Neznáme jednotky a viac rozsahov vrátia celý obsah. Checksums opisujú celý súbor. Proxy bez cache najprv stiahne a overí celý súbor. Príklady curl: `/maven/?action=help`.

---

### Súvisiace témy

[Repozitáre](repositories.md) · [Súbory a metadáta](parts.md) · [Prístupové pravidlá](security.md)
