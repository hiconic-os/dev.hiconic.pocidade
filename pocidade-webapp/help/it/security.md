<!-- help: security; revision: 1 -->
# Regole di accesso

## Valutazione delle regole {#evaluation}

Si valutano solo le regole esplicitamente configurate sul repository, dall’alto in basso. Decide l’ultima corrispondente; negazione e specificità non hanno priorità automatica. Senza corrispondenza l’accesso è negato.

Gli utenti con un ruolo amministrativo configurato possono sempre correggere queste impostazioni. Accesso ai contenuti e operazioni richiedono comunque regole corrispondenti.

## Destinatari {#audience}

Una regola può indicare più ruoli; ne basta uno. Tutti include gli anonimi e può abilitare consultazione o download pubblici. Gli identificatori tecnici dei ruoli non vengono tradotti.

## Azioni {#actions}

Seleziona operazioni consentite o negate insieme ai contenuti. Lettura e pubblicazione hanno permessi distinti. Un endpoint Maven pubblico non apre l’amministrazione. I rifiuti restituiscono motivi modellati.

I gruppi vengono valutati in ordine, inclusi gruppi annidati e riferimenti. Una regola non corrispondente si astiene. Una regola terminale corrispondente termina tutta la valutazione. Le condizioni usano il linguaggio comune con confronti diretti di coordinate e parti; `latest` e `requiredByViews` non sono disponibili. La verifica di accesso spiega le decisioni prima del salvataggio.

La lettura delegata richiede il consenso della sorgente per lo specifico utilizzatore e l’attivazione sul delegate composite o base view. Vale solo per navigazione e download, mai per pubblicazione, eliminazione o gestione. Il consenso non si propaga automaticamente ad altri delegate.

**Libreria e composizione:** Senza una regola corrispondente l’accesso è negato. I gruppi condivisi valgono solo se referenziati esplicitamente. Un ambito vuoto indica disponibilità ovunque, non applicazione automatica. Aggiungere apre un solo dialogo con pagine impilate e percorso di navigazione. La scelta offre nuove regole, gruppi, esempi e definizioni salvate insieme. Le definizioni salvate inseriscono riferimenti, gli esempi copie indipendenti. Nuove regole e gruppi restano inizialmente bozze locali. Un gruppo può riaprire la scelta nello stesso dialogo. Tornare indietro scarta solo le bozze abbandonate dopo conferma, preservando la pagina precedente. Salva copia nella libreria crea una definizione riutilizzabile lasciando indipendente la regola locale. Consenti tutto permette anche pubblicazione, eliminazione e gestione anonime, senza terminare la valutazione.

Il gruppo aperto è già il contesto della pagina e non compare come nodo radice aggiuntivo. Vale anche per le regole del repository. La lista parte dai suoi elementi. Aggiungi regola agisce sempre sul gruppo aperto, indipendentemente dalla selezione. Per aggiungere in un sottogruppo, aprilo prima in modifica.

---

### Argomenti correlati

[Filtri dei contenuti](filters.md) · [Repository](repositories.md) · [Risoluzione dei problemi](diagnostics.md)

Scegli i ruoli dal catalogo attivo della piattaforma con ricerca e paginazione. Il server ricontrolla i collegamenti al salvataggio. L’inserimento manuale richiede di accettare l’avviso: il nome non è verificato e può concedere accesso quando il ruolo verrà introdotto. Non viene creato alcun ruolo. Le etichette manuali restano contrassegnate; la selezione di un ruolo noto verifica il collegamento. I ruoli rimossi appaiono sconosciuti. Le vecchie associazioni libere vengono migrate una volta come manuali. È una verifica per nome tra archivi separati, non una chiave esterna o rinomina automatica.
