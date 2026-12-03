<!-- help: resolver; revision: 13 -->
# Risoluzione delle dipendenze

## Dati di ingresso {#inputs}

Scegli repository, visita e ambito. I nodi iniziali usano `groupId:artifactId#version`, anche intervalli. Ctrl+Spazio propone coordinate note; frecce e Invio selezionano. Classpath risolve per il percorso classi; il grafo transitivo offre un’analisi più ampia.

Tab estende le coordinate fino al prefisso comune più lungo dei risultati noti. Se resta ambiguità, i suggerimenti rimangono aperti; frecce e Invio selezionano un risultato. Un risultato unico viene completato interamente. Un elenco troncato non prova l’unicità. Aprire o chiudere un ramo conserva righe e posizione di scorrimento; vengono create solo le nuove righe visibili.

Durante la risoluzione, il pannello corrente è protetto da clic e modifiche tramite tastiera. L’indicatore appare dopo un secondo; le richieste rapide non fanno lampeggiare la maschera.

La risoluzione viene eseguita in background. Dopo una breve attesa, il pannello mostra fase, numero di dipendenze risolte e attività corrente. Annulla risoluzione richiede l’arresto; lo stato di annullamento resta visibile fino al termine della pulizia. Le altre schede restano disponibili. Le schede nascoste sospendono le richieste di stato e le riprendono quando selezionate. Il collegamento identifica l’esecuzione senza esporre l’indirizzo del server.

Il grafo viene recuperato dopo il completamento. Dopo la decodifica nel browser, la copia sul server viene liberata. Se trasferimento o conferma falliscono, le richieste autenticate rinnovano una breve conservazione per inattività. Un risultato abbandonato scade automaticamente, normalmente dopo 60 secondi. Riavvio, scadenza o rilascio richiedono una nuova risoluzione; repository e dipendenze iniziali restano nel collegamento. L’API sincrona rimane disponibile.

Ogni scheda del resolver possiede il proprio scope di aggiornamento del repository. La prima risoluzione lo apre; quelle successive lo riutilizzano, anche con terminali o opzioni diversi. **Aggiorna stato del repository** apre un nuovo scope e risolve di nuovo con i parametri correnti. Cambiare repository elimina lo scope della scheda. Le altre schede sono indipendenti; le sottoschede di analisi usano il grafo già caricato. L’orario indica quando lo stato è stato acquisito. È un contesto di aggiornamento/cache, non uno snapshot immutabile del database.

La durata dello scope è distinta dall’attualità del repository. Finché questa scheda e la pagina del browser sono visibili, gli heartbeat rinnovano la validità prima della scadenza, normalmente dopo cinque minuti. Il rinnovo non aggiorna metadati, orario di acquisizione o cache compilata. Le schede nascoste sospendono gli heartbeat. Se lo scope scade o diventa invalido, la prossima risoluzione ne apre uno nuovo automaticamente; l’azione non viene bloccata. Uno scope rifiutato dal server viene ritentato una volta con un nuovo scope. **Aggiorna stato del repository** continua a forzare un aggiornamento immediato e una nuova risoluzione.

L’indicatore misura il tempo dall’ultimo aggiornamento reale: verde sotto un minuto, giallo da uno, arancione da cinque e rosso da quindici. L’età è mostrata anche come testo. Gli heartbeat non la azzerano. I colori indicano l’età, non uno snapshot o una garanzia che altri client non abbiano modificato dati.

Il completamento delle coordinate ora procede per strutture. Digita `com` e premi Tab per estendere il prefisso comune dei gruppi; scegli un gruppo che termina con `:` per passare agli artifact. Le proposte degli artifact terminano con `#`; seguono le versioni. È ammesso anche un frammento del nome senza gruppo. Tab completa fino alla prossima ambiguità, senza scegliere arbitrariamente. Frecce ed Enter o un clic scelgono esplicitamente. Tab attraversa automaticamente `:` e `#` e prosegue per tutti i livelli univoci. Si ferma solo dove i candidati differiscono, anche dentro un nome o una versione. Una sola coordinata completa viene inserita per intero. Ctrl+Space elenca gruppi anche nel campo vuoto. Escape chiude le proposte; poi Tab può spostare normalmente il focus. Si propongono solo contenuti noti e autorizzati, non l’intero catalogo upstream. Il prefisso comune considera tutti i candidati visibili anche quando il popup ne mostra solo dodici.

I campi stretti mostrano soprattutto artifact e versione fuori dalla modifica. La coordinata completa resta il valore reale e il tooltip; selezionare e copiare continua a copiare tutto. Durante la modifica Home, End e scorrimento orizzontale funzionano normalmente. Il completamento posiziona il cursore dopo il testo inserito. Anche frammenti del nome senza gruppo sono ammessi, ma le ambiguità vanno ristrette o selezionate esplicitamente.

Titolo e aiuto sono nel pannello dei controlli con bordo discreto. Trascina il divisore tra controlli e risultati oppure usa Sinistra/Destra, Home ed End con il focus sul divisore. La larghezza viene ricordata. Modulo, storico e albero mantengono aree di scorrimento separate.

L’azione informazioni accanto al nodo apre i dettagli in una finestra di dialogo. Escape o Chiudi riporta all’albero; selezionare una riga non apre i dettagli. Il pannello di avanzamento mantiene il proprio spazio nei controlli. Anche il divisore tra menu principale e area di lavoro si regola con mouse o tastiera e conserva la larghezza.

L’icona del pannello accanto al titolo nasconde controlli e registro, lasciando tutta la larghezza al grafo. L’icona nell’intestazione del risultato li ripristina. Input, larghezza, avanzamento e rami aperti restano invariati, senza una nuova risoluzione.

## Opzioni del grafo {#graph}

I badge attivano separatamente dipendenze, dipendenti, genitori e import. Gli ultimi due sono normalmente spenti. I dipendenti provengono dalla risoluzione caricata, non dall’intero server. Una scheda nodo cambia punto iniziale senza risolvere ancora.

## Opzioni di visualizzazione {#display}

La colonna delle dipendenze, groupId e scope sono disattivati per impostazione predefinita. Attivali quando servono. I gruppi compaiono comunque automaticamente per distinguere le identità o spiegare una rilocazione.

La colonna artefatto mostra la soluzione; quella opzionale dipendenza mostra versione richiesta e differenze d’identità. groupId può essere nascosto salvo per distinguere. Le modifiche visive conservano l’espansione; rimuovere tipi di collegamento richiude l’albero ai nodi iniziali.

## Filtro della risoluzione {#filter}

Ogni analisi con più voci iniziali ha un filtro locale proprio, inclusi terminali, risultati e conflitti. Una vista con una sola radice non necessita del filtro elenco. Il contatore indica radici corrispondenti / totali; le relazioni espanse restano complete. Ogni scheda conserva la propria ricerca. La riga dei metadati mostra secondi, poi minuti, l’ora dopo un’ora e data e ora dopo un giorno. Il colore indica il tempo dall’ultimo aggiornamento reale; il timestamp esatto è nel tooltip.

- Il testo semplice, come `core`, cerca in groupId, artifactId e versione senza distinguere maiuscole.
- Le abbreviazioni CamelCase corrispondono ai segmenti del nome: `GCA` trova `gm-core-api`; `RMo` trova `resource-model`. Ogni maiuscola inizia il segmento successivo separato da trattino, secondo l’idea del quick-import di Eclipse.
- `*` rappresenta qualsiasi numero di caratteri, `?` un carattere. I modelli coprono l’intero campo: `*core*`, `com.braintribe.*:GCA#2.*`.
- `group:artifact#version` limita i campi separatamente. I campi vuoti non restringono: `:GCA`, `#2.*`, `com.braintribe.gm:`. Il testo semplice nel campo cerca una sottostringa; caratteri jolly e CamelCase seguono le regole sopra.
- Tutti i termini separati da spazi devono corrispondere: `braintribe core #2.*`.
- Gli apici singoli richiedono il valore esatto del campo: `'gm-core-api'`.
- Escape o il pulsante di cancellazione rimuove il filtro. Opzioni del grafo e rami espansi restano invariati.

Il pannello di avanzamento ha dimensioni stabili e scorrimento proprio. Segue le nuove voci finché **Blocco scorrimento** è disattivato; sbloccarlo mostra l’ultima voce. La durata totale e le durate dei passaggi avanzano durante l’esecuzione e restano fisse al termine. Il completamento con Tab attende anche una ricerca di coordinate in corso: non serve premere nuovamente.

I passaggi conclusi mostrano solo nome, stato e durata. Il tooltip contiene contatori e l’ultima dipendenza concreta; il progresso attivo resta visibile. Le schede di analisi vengono create al primo utilizzo e poi mantenute, conservando filtri, opzioni, rami espansi e posizione di scorrimento senza nuova risoluzione.

---

### Argomenti correlati

[Ricerca artefatti](search.md) · [File e metadati](parts.md) · [Risoluzione dei problemi](diagnostics.md)
