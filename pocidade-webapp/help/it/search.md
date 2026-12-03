<!-- help: search; revision: 5 -->
# Ricerca artefatti

## Cerca {#query}

Come nel risolutore, i filtri sono a sinistra e i risultati a destra. Trascina il separatore per ridimensionare i pannelli. Puoi nascondere i controlli per ampliare i risultati; filtri e risultati vengono mantenuti. Ogni pannello scorre indipendentemente.

Cerca gruppo, artefatto o versione, eventualmente in un repository. I risultati rispettano i permessi. I proxy trovano cache e upload locali, non tutti i file upstream sconosciuti.

## Selezione del repository {#repositories}

I campi repository consentono anche la digitazione con suggerimenti. Tab o Invio completa un prefisso univoco; pagine incomplete non implicano mai unicità. La selezione concreta accetta solo repository noti del tipo appropriato. Il selettore resta disponibile per filtrare e scorrere elenchi lunghi. Il filtro di ricerca accetta anche schemi liberi.

Lascia vuoto il filtro per cercare in tutti i repository memorizzati. Inserisci un nome esatto o un modello per il nome completo: * indica qualsiasi sequenza e ? un carattere. Il selettore accanto apre i repository Maven esistenti. La finestra filtra per frammento del nome o modello e carica altre pagine durante lo scorrimento. La scelta modifica solo il campo; Cerca applica il filtro. Escape o Annulla conserva il valore precedente. I permessi restano validi per ogni risultato e le viste mantengono i vincoli di versione.

## Regole di ricerca salvate {#rules}

Scegli una regola salvata nel modulo e applica Cerca. Il selettore condiviso permette anche di creare o modificare regole; nessuna regola rimuove il filtro. La regola resta nell’URL e cambiando la vista dei risultati. Usa le versioni visibili già note localmente; latest è calcolato prima del testo e dei filtri di coordinate. Una regola locale seleziona il proprio repository. Le regole basate sulle viste richiedono un repository concreto. Le regole di ricerca non concedono diritti sui contenuti.

## Risultati {#results}

Scegli artefatti raggruppati con versioni o una riga per versione. Lo scorrimento carica altre pagine. Selezionare un artefatto senza versione mostra metadati; aprire una versione mostra i file. Le intestazioni cambiano l’ordine.

## Schede dell’area di lavoro {#tabs}

Il + accanto alla ricerca Maven apre una ricerca indipendente. I link di artefatti e risoluzione aprono altre schede conservando i risultati. Il divisore regola risultati e dettagli senza far scorrere le schede.

---

### Argomenti correlati

[File e metadati](parts.md) · [Risoluzione delle dipendenze](resolver.md)
