<!-- help: operations; revision: 12 -->
# Operazioni del repository

## Sincronizzazione {#sync}

La sincronizzazione richiede la riflessione di artefatti e parti upstream. Verifica i payload con hash di inventario o HTTP, usando un file checksum quando necessario. I checksum sono virtuali; le firme restano parti reali. Si trasferiscono al massimo cinque parti in parallelo. L’inventario GitHub usa pagine GraphQL persistenti con contatori.

## Acquisizione {#takeover}

Sposta le pubblicazioni su Pocidade e interrompi quelle upstream prima dell’acquisizione. Servono riflessione completa e verifica finale. Il repository diventa nativo mantenendo nome, URL, permessi e contenuti. Una pianificazione incompatibile viene disattivata.

## Controllo operazioni {#control}

Apri un’operazione dalla lista del repository o dal monitor globale. La scheda propria mostra input immutabili, attività, selezione e diagnostica. Il diario espone fasi, contatori, progressi e cause modellate. Pausa conserva i checkpoint; annullare ferma nuovo lavoro e completa la pulizia necessaria. Leases nel database consentono ripresa e passaggio fra repliche. Una nuova esecuzione con gli stessi dati è modificabile. Eliminare la cronologia non elimina contenuti del repository.

Un’operazione interrotta riprende la stessa fase dal punto salvato. Selezione, elenchi delle parti e trasferimenti verificati restano; le pagine GitHub salvate vengono ripristinate localmente senza ripetere la scansione remota. Prima della ripresa mostra segmenti precedenti della stessa operazione. La pausa manuale resta attiva. Esegui di nuovo apre una nuova esecuzione modificabile con gli stessi parametri. Nelle finestre strette passa tra parametri e avanzamento.

## Eliminazione basata su regole {#delete}

L’eliminazione opera sullo storage locale nativo o proxy, senza eliminare implicitamente delegates composite o basi view. Prima calcola una selezione paginata, poi attende conferma manuale. Controlla i permessi per ogni versione e parte. Dati modificati fermano il lavoro. Record eliminati in lotti precedono il rilascio dei payload senza riferimenti; quelli condivisi restano. Un proxy può scaricare di nuovo. L’eliminazione pianificata abilitata esplicitamente non attende conferma interattiva.

La selezione salvata usa una tabella compatta con filtro e paginazione infinita. I collegamenti aprono i dettagli normali dell’artifact. Il punto interrogativo apre motivi e regola salvata in una finestra separata senza espandere tutte le righe. Consultare, filtrare e scorrere non ricalcola la selezione da eliminare.


La pulizia origine ha una scheda dedicata nel repository proxy. Elimina versioni remote e conserva la cache locale. Configurare credenziali amministrative separate: quelle di lettura non vengono mai usate per eliminare. Serve inoltre il permesso `deleteUpstream` per ogni versione selezionata. La regola seleziona cosa ELIMINARE; esprimere le protezioni tramite esclusioni, per esempio `groupId is "com.example" and not latest("#.#~")`. La famiglia del proprio artifact-index è sempre esclusa.

Un’esecuzione manuale congela la selezione e attende conferma. La ripresa mantiene tale selezione. GitHub usa il catalogo GraphQL completo e identificatori REST stabili. Pocidade delega selezioni esatte limitate a operazioni remote idempotenti. Maven generico richiede un artifact-index dichiarato completo e HTTP DELETE sulla directory della versione; le modifiche ai metadati richiedono ETag forti e scritture condizionali. Capacità non supportate causano un errore, senza tentare eliminazioni alternative.

I metadati vengono aggiornati per artefatto. GitHub e Pocidade gestiscono i propri metadati Maven; per Maven generico vengono corretti elenchi di versioni e file checksum. Un artifact-index configurato riceve voci di eliminazione. Le correzioni pendenti vengono persistite e impediscono la rimozione della cronologia o altre operazioni sul repository fino alla ripresa riuscita. Annullare ferma nuove eliminazioni e completa le correzioni necessarie; pausa o arresto conserva la continuazione. Eliminazione locale e pulizia origine hanno pianificazioni separate. Le esecuzioni automatiche non richiedono conferma interattiva.

## Organizzazione dello spazio di lavoro {#workspace}

Gestisci apre una scheda principale indipendente per repository, con configurazione, accesso, sincronizzazione ed eliminazione. Le sezioni contengono regola, pianificazione e lista delle operazioni. Esegui apre la pagina concreta e parte; l’eliminazione manuale richiede comunque conferma della selezione. Un’esecuzione singola parte dall’input senza cambiare impostazioni. Una regola vuota sceglie tutti i contenuti corrispondenti. Operazioni è il monitor globale. Maven e NPM hanno aree distinte, senza Overview separato.

## Pianificazioni e cronologia {#schedule}

La regola sceglie il contenuto, la pianificazione il momento, l’operazione una singola esecuzione. Il dialogo supporta intervalli, ore giornaliere e giorni settimanali con fuso IANA. Disattivare conserva i dati. Le scadenze perse producono al massimo un recupero; lavoro incompleto rinvia l’avvio. L’ora legale non duplica esecuzioni. Creazione e avanzamento del calendario sono atomici fra repliche. I ruoli del chiamante sono delegati; i permessi correnti vengono verificati.

Le operazioni manuali restano fino alla rimozione esplicita. Le automatiche copiano i termini alla creazione: 30 giorni per successo, 90 per errore, 30 per annullamento. Il termine parte dalla conclusione; modifiche successive non sono retroattive. Conserva cronologia esclude dalla scadenza. Lavori attivi, in pausa o con pulizia dati pendente non vengono rimossi automaticamente. La pulizia in lotti rimuove solo cronologia e checkpoint.

[Rules](selection-rules.md) · [Parts](parts.md)


Per l’eliminazione locale in un repository Maven nativo, le impostazioni della pianificazione consentono anche di scegliere un criterio di pulizia salvato per quel repository. La regola seleziona i candidati; il criterio protegge le versioni più recenti, i marcatori di rilascio e le viste configurate. L’esecuzione immediata usa entrambe le impostazioni, mentre quella occasionale parte indipendentemente. Ogni esecuzione pianificata salva un’istantanea del criterio attuale e rivaluta le fonti di protezione senza conferma interattiva. Un criterio mancante o una vista obbligatoria non risolta interrompe la pulizia. I criteri collegati non possono essere eliminati o spostati a un altro repository finché sono usati dalla pianificazione. Le operazioni esistenti mantengono le proprie istantanee. Una pianificazione errata può comunque essere disattivata.

## Importazione dipendenze {#dependency-import}

Scegli sorgente (anche composite), destinazione con storage e coordinate terminali. Remote accede all’upstream senza storage locale; i nuovi Remote sono riservati agli amministratori. L’importazione usa un percorso di download fisso come Jinni, senza riduzione dei conflitti classpath. Per impostazione predefinita runtime include compile e runtime, escludendo le dipendenze opzionali. compile aggiunge provided; test include compile e test. Gli ambiti selezionati si combinano. Parents, BOM importati e rilocazioni restano inclusi, evitando percorsi illimitati fra integrazioni di test e opzionali. L’inventario comprende nomi standard e liberi; elenchi di parti vuoti scoprono tutte le parti disponibili.

Il processo risolve una volta e salva analisi modellata compressa, versioni concrete, hash POM e manifesto delle parti. Le schede sono Terminals, Solutions, Licenze e Identificazioni delle parti. Clashes, Unresolved e Incomplete appaiono solo se non vuote. Gli utilizzatori di una licenza o parte si aprono in una scheda di artefatti. I collegamenti aprono la sorgente prima del completamento, poi la destinazione. Badge e filtri limitano la visualizzazione; Attività conserva il registro separato.

Prima della conferma, caselle degli artefatti ed Escludi sottoalbero riducono l’importazione. Il sottoalbero segue dipendenze, parents e imports e può quindi escludere dipendenze condivise; un avviso segnala la possibile incompletezza. Un tipo come :jar.sigstore.json può essere escluso per tutti gli artefatti. I POM restano per gli artefatti selezionati. Reimposta selezione ripristina tutto. Le modifiche sono salvate subito sul server con controllo della revisione, senza risolvere nuovamente gli intervalli. La conferma blocca la selezione. I badge mostrano file già presenti rispetto a quelli previsti alla preparazione; la presenza è ricontrollata al trasferimento.

Le categorie distinguono permissiva, copyleft, limitata, proprietaria, sconosciuta e assente. La dichiarazione POM ereditata più vicina mantiene l’origine; più licenze non implicano AND o OR. Le aspettative richiedono verifica, open source o licenza permissiva; dubbi richiedono conferma, non un divieto definitivo. Non è approvazione legale. Dati mancanti conservano risultati raggiungibili e Reasons. File esistenti sono saltati; hash incompatibili e corruzione restano errori. Fino a cinque parti sono trasferite in parallelo con verifica. La ripresa conserva file, versioni e selezione. Eliminare la cronologia rimuove risorse di analisi e manifesti propri, mai gli artefatti importati.


La diagnostica dei trasferimenti è nella scheda Diagnostica: tempi aggregati, stati HTTP e fonti checksum. I tempi paralleli e annidati si sovrappongono. Le versioni vuote rimangono come avvisi nella selezione; il precaricamento continua, mentre l’acquisizione resta bloccata finché il problema non è risolto.
