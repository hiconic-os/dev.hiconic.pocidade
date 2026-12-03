<!-- help: maven; revision: 1 -->
# Accesso HTTP Maven

## URL dei repository {#urls}

La radice Maven è normalmente `/maven/<repository>/`, configurabile al deployment. Il link Sfoglia mostra l’URL effettivo. L’API amministrativa è separata in `/api/v1/pocidade`; la webapp usa Web-RPC.

## Esplorazione directory {#browsing}

Le directory offrono HTML con coordinate cliccabili. Richiedi JSON o YAML tramite Accept o `?accept=application/json`. `?action=help` spiega parametri e metodi. Gli archivi usano `action=archive`; il clic ordinario scarica.

## Download e pubblicazione {#downloads}

GET scarica, HEAD restituisce intestazioni, PUT pubblica nei repository nativi o proxy scrivibili e OPTIONS elenca metodi. POST e DELETE restituiscono 405; elimina tramite API amministrativa. I download includono checksum e cache disponibili. I metadati hanno freschezza minore dei file immutabili.

I download dichiarano `Accept-Ranges: bytes`. GET accetta un solo intervallo: `Range: bytes=0-1023`, `bytes=1024-` o `bytes=-1024`. Il successo restituisce 206 con Content-Range e Content-Length; un intervallo impossibile restituisce 416, `Content-Range: bytes */size` e una Reason InvalidArgument. HEAD ignora Range. If-Range accetta un ETag forte corrispondente; altrimenti restituisce il file completo con 200. Le date valgono solo per file immutabili. Unità sconosciute e intervalli multipli producono una risposta completa. I checksum descrivono l’intero file. Un proxy senza cache scarica e verifica prima tutto il file. Esempi curl: `/maven/?action=help`.

---

### Argomenti correlati

[Repository](repositories.md) · [File e metadati](parts.md) · [Regole di accesso](security.md)
