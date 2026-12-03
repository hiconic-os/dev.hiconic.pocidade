<!-- help: cleanup; revision: 1 -->
# Anteprima di pulizia

## Regole di pulizia {#rules}

Salva una regola con nome per un repository Maven nativo. Gruppo e artefatto usano espressioni regolari sull’intero campo; i campi vuoti includono tutto. L’intervallo limita i candidati. La protezione dell’ultima versione considera ogni linea principale o secondaria, anche fuori dall’intervallo. L’età minima usa il caricamento più recente noto delle parti. Le pubblicazioni incomplete e i marcatori selezionati rimangono protetti.

## Fonti di protezione {#sources}

Le viste collegate vengono trovate tramite il grafo dei repository. Scegli rilascio, sviluppo o tutte le qualità; le viste senza qualità dichiarata restano incluse per prudenza. Le viste selezionate esplicitamente aggiungono protezione. Gli artefatti di viste storiche possono essere indicati con base, dipendenze, qualità e mappature senza creare un altro endpoint. Le viste richieste vengono risolte nuovamente. Definizioni, lock e filtri effettivi proteggono le versioni fisiche. Gli errori rendono indeterminate le versioni senza altre protezioni.

## Risultati {#results}

Solo anteprima: nessun artefatto o file viene eliminato. Ogni esecuzione apre una scheda e salva un’istantanea immutabile con regola e motivi di protezione. Filtra per decisione o coordinate, ordina e carica altre pagine. Seleziona una riga per le spiegazioni; i collegamenti aprono normali schede artefatto. La dimensione referenziata non stima lo spazio liberato perché i contenuti possono essere condivisi. La lettura è paginata e ogni anteprima include al massimo 10.000 versioni selezionate. Restringi la regola per volumi maggiori. Pianificazione ed eliminazione non sono ancora disponibili.

---

[Viste repository](views.md) · [Repository](repositories.md)
