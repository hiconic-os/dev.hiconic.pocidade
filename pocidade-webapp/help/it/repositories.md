<!-- help: repositories; revision: 4 -->
# Repository

## Tipi di repository {#types}

I repository nativi conservano file. I proxy accettano anche upload e recuperano file mancanti. I compositi delegano in ordine; le viste limitano una base. Sono ammesse deleghe annidate, senza cicli.

## Configurazione {#configure}

Assegna un nome stabile, scegli il tipo e salva. Configurazione e regole hanno schede separate. Il salvataggio resta fuori dall’area scorrevole. Le credenziali upstream si gestiscono separatamente e si salvano subito.

**Usa cache locale dei file** conserva i contenuti su ogni replica, indipendentemente dal sistema di archiviazione. Vale la configurazione del repository fisico proprietario; compositi e viste usano la stessa impostazione. Salvare le modifiche al repository. Capacità, directory e accessi simultanei sono configurati nell’applicazione. I contenuti vengono verificati prima di entrare nella cache; i file completi possono sopravvivere a un riavvio. Senza cache, lo streaming usa direttamente lo storage con lo stesso limite di accesso.

La cache registra accessi riusciti e mancanti in statistiche limitate in memoria, che perdono peso nel tempo. Il primo accesso non viene memorizzato. I contenuti riutilizzati possono essere scritti durante il download, senza copia completa preventiva. La sostituzione richiede un vantaggio significativo. Download attivi e scritture riservate contano nel limite. Senza spazio o in caso di errore della cache, la consegna continua dallo storage. Le richieste parziali rimangono tali.

## Elimina {#delete}

L’eliminazione richiede un repository vuoto e privo di riferimenti da altri repository. Un rifiuto appare nelle notifiche con motivo dettagliato nel registro. Questa schermata non offre pulizia automatica pianificata.

Crea repository dall’azione nella scheda Repository. **Gestisci** apre configurazione, accesso e sincronizzazione. Lo stato di salvataggio riguarda configurazione e accesso; credenziali e regola di sincronizzazione si salvano subito e separatamente. Chiudere un modulo invariato non richiede conferma; le modifiche pendenti richiedono conferma prima di essere scartate.

---

### Argomenti correlati

[Repository proxy](proxy.md) · [Repository compositi](composite.md) · [Regole di accesso](security.md)

## Cache in memoria {#caches}

Le cache conservano strutture dei repository e documenti analizzati; lo storage persistente resta autorevole. Il caricamento su richiesta è predefinito. Gli amministratori possono svuotare un repository con i delegati oppure tutti. L’opzione repliche avvisa le altre istanze. I documenti analizzati condivisi riguardano tutti i repository e vengono eliminati solo se selezionati. Dopo una pulizia manuale gli ambiti di risoluzione ricostruiscono il loro stato locale. La configurazione consente di disattivare il precaricamento oppure caricare strutture e documenti, con capacità limitata.
