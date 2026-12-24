<!-- help: security; revision: 1 -->
# Regole di accesso

## Valutazione delle regole {#evaluation}

Le regole seguono l’ordine: globali, poi del repository. Decide l’ultima corrispondente; negazione e specificità non hanno priorità automatica. Senza corrispondenza, accesso negato. Riordina trascinando o con Su/Giù.

## Destinatari {#audience}

Una regola può indicare più ruoli; ne basta uno. Tutti include gli anonimi e può abilitare consultazione o download pubblici. Gli identificatori tecnici dei ruoli non vengono tradotti.

## Azioni {#actions}

Seleziona operazioni consentite o negate insieme ai contenuti. Lettura e pubblicazione hanno permessi distinti. Un endpoint Maven pubblico non apre l’amministrazione. I rifiuti restituiscono motivi modellati.

Le sequenze vengono valutate in ordine, incluse sequenze annidate e riferimenti. Una regola non corrispondente non decide. Vince l’ultima regola corrispondente, salvo una regola terminale che arresta tutta la valutazione. Le politiche nominate possono essere referenziate o copiate; i riferimenti interni restano tali. I modelli sono punti di partenza modificabili, non dati sincronizzati. Le condizioni usano il linguaggio di selezione condiviso per coordinate e parti. `latest` e `requiredByViews` non sono disponibili per l’accesso. Verifica le decisioni prima di salvare.

La lettura delegata richiede il consenso della sorgente per lo specifico utilizzatore e l’attivazione sul delegate composite o base view. Vale solo per navigazione e download, mai per pubblicazione, eliminazione o gestione. Il consenso non si propaga automaticamente ad altri delegate.

**Dove si gestisce l’accesso?** Le regole globali vengono eseguite automaticamente prima delle regole di ogni repository. Le regole riutilizzabili sono solo blocchi: salvarle non attiva permessi. Senza repository sono disponibili ovunque; con un repository, solo lì. I riferimenti restano collegati, le copie sono indipendenti. I gruppi con nome conservano l’ordine di valutazione; quelli vuoti non hanno effetto. Il modello «Consenti tutto» permette anche pubblicazione, eliminazione e gestione anonime. Non termina la valutazione: regole successive possono sostituirlo. Pubblicare include caricare parti di artefatti.

La libreria distingue **Blocchi salvati** ed **Esempi inclusi** in base all’uso, non alla memorizzazione. Regole singole e gruppi salvati possono essere referenziati o copiati; gli esempi sono punti di partenza. Il selettore mostra prima un’anteprima non modificabile. Nuova regola e Nuovo gruppo aprono editor diversi. Una regola singola ha il proprio modulo senza un gruppo artificiale. La modifica di una regola figlia apre un livello separato: Applica trasferisce le modifiche alla bozza del gruppo, Annulla le scarta. Personalizza copia non modifica il blocco salvato. Una copia non salvata non può essere referenziata.

---

### Argomenti correlati

[Filtri dei contenuti](filters.md) · [Repository](repositories.md) · [Risoluzione dei problemi](diagnostics.md)
