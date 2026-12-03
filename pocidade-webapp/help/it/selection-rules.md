<!-- help: selection-rules; revision: 2 -->
# Regole di selezione

## Gestione regole {#manage}

Gestisci regole con nome nella scheda. Il dialogo di scelta usa lo stesso editor e consente di creare regole. Chiave, nome e descrizione spiegano la regola. Salva prima di scegliere; crea una copia per una variante indipendente.

## Ambito della regola {#scope}

Una regola è globale o appartiene a un repository. Le regole locali referenziano regole globali o dello stesso repository. Le globali referenziano globali. Il repository per la valutazione si sceglie separatamente. Per cambiare ambito crea una copia.

## Espressione {#expressions}

Combina con and, or, not e parentesi. I campi sono groupId, artifactId e version. Usa is o matches per il testo e in per le versioni. groupId matches "foo.bar.*" seleziona sottogruppi diretti; "foo.bar.**" anche quelli più profondi. Entrambi escludono foo.bar. latest("#.#~") sceglie la versione più recente per intervallo secondario e artefatto. latest("1.1~") e latest("[1.0,2.0)") usano intervalli concreti. I pattern dei qualificatori non sono ancora definiti.

## Riferimenti alle regole {#references}

Usa @name, @global/name o @repo/name. I nomi ambigui sono respinti. I riferimenti si legano a identità stabili e sopravvivono alle rinomine. Cicli ed eliminazione di regole referenziate sono impediti. La scheda degli usi mostra i riferimenti diretti salvati.

## Anteprima {#preview}

L’anteprima valuta versioni già note. Tutti gli operandi usano lo stesso inventario; i vincoli di versione non cambiano i vincitori di latest. requiredByViews conferma i candidati tramite repositoryview.yaml e può scaricare definizioni. Seleziona versioni note corrispondenti e riferimenti alle definizioni. Non è un inventario completo dell’origine né un’importazione.

I candidati di `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` sono scelti indipendentemente nell’inventario completo. Il descrittore conferma il tipo; la qualità ammette `any`, `release` o `development`. Definizioni e dipendenze sono valutate senza i normali filtri di contenuto. Solo dopo il risultato è combinato con la regola esterna, per esempio `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. Sono incluse le ultime versioni di ogni linea minor e quelle richieste dai release nel gruppo scelto.

---

[Anteprima di pulizia](cleanup.md) · [Viste repository](views.md)

`requiredByViews(...)` comprende gli artefatti delle viste stesse, le loro definizioni transitive e i descrittori parent/BOM necessari a ricostruirle, oltre alle versioni selezionate dai filtri. Non occorre creare un repository di vista. Una regola di eliminazione come `not requiredByViews(artifactId matches "*-release", quality: "release")` conserva queste viste di rilascio insieme al loro contenuto. Le condizioni booleane esterne restano valide; la protezione dei marcatori di rilascio è un’impostazione separata.
