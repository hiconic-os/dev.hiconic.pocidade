<!-- help: proxy; revision: 4 -->
# Repository proxy

## URL upstream {#upstream}

Imposta l’URL radice Maven, non quello di un artefatto. I file mancanti vengono recuperati e memorizzati su richiesta. La ricerca vede cache e upload locali, non tutti i file upstream sconosciuti.

Scegli **Accesso upstream** indipendentemente dalla fonte delle modifiche. **Maven HTTP** usa il normale accesso Maven. **GitHub Packages** abilita la lettura del catalogo tramite API GitHub; proprietario e repository devono corrispondere all’URL Maven. **Pocidade API** richiede endpoint API e nome del repository. La fonte delle modifiche determina l’aggiornamento, non le API disponibili. Le configurazioni esistenti vengono migrate; creando un proxy, un URL GitHub suggerisce il tipo di accesso corrispondente.

## Credenziali upstream {#credentials}

Durante la creazione di un proxy puoi abilitare le credenziali e inserire nome utente e password o token. Un solo salvataggio crea repository e credenziali in modo atomico. L’API non restituisce mai password. Per i proxy esistenti usa il dialogo riservato separato; una sostituzione vuota conserva il segreto. Quando converti un repository nativo esistente, salva prima la nuova natura.

## Fonte delle modifiche {#freshness}

L’accesso Pocidade usa automaticamente l’API del cursore. Altre fonti usano artifact-index o finestre di aggiornamento. Un indice parziale segnala modifiche senza escludere voci assenti. I metadati sigillati non vengono aggiornati normalmente.

Un artifact-index completo determina automaticamente la competenza del repository: gli artefatti assenti non vengono richiesti a quella sorgente. Le pubblicazioni locali restano disponibili. Contrassegnare un indice parziale come contenente solo modifiche: non deve escludere artefatti sconosciuti. I filtri espliciti possono restringere ulteriormente la competenza.

---

### Argomenti correlati

[Sincronizzazione e acquisizione](operations.md) · [Filtri dei contenuti](filters.md) · [Accesso HTTP Maven](maven.md)
