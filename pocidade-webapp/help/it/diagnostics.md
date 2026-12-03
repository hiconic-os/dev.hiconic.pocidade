<!-- help: diagnostics; revision: 2 -->
# Risoluzione dei problemi

## Notifiche e motivi {#reasons}

Gli errori generano notifiche. Il registro mostra le ultime 100 notifiche della visita con motivi tecnici. Credenziali mancanti o diritti insufficienti portano alla schermata di accesso senza esporre l’applicazione.

Gli errori noti ricevono un messaggio chiaro o una gestione specifica: credenziali scadute portano all’accesso, errori di sintassi delle regole restano nell’editor. Gli errori sconosciuti mostrano inizialmente solo il primo messaggio. Apri i dettagli tecnici per vedere tipi e albero completo delle cause. Vale per richieste, operazioni e nodi della risoluzione.

## Ripristino {#recovery}

In caso di conflitto, ricarica prima di riprovare per non sovrascrivere altri amministratori. Per operazioni fallite, correggi e riprendi. Dopo modifiche a upstream o vincoli, avvia un nuovo lavoro; i file in cache restano riutilizzabili.

## Ispezione {#inspection}

API Explorer espone richieste modellate per esperimenti. Explorer permette agli amministratori autorizzati di esaminare i dati oltre le schermate. Usa `?action=help` sul Maven per i controlli HTTP e il risolutore per analizzare dipendenze.

---

### Argomenti correlati

[Sincronizzazione e acquisizione](operations.md) · [Regole di accesso](security.md) · [File e metadati](parts.md)
