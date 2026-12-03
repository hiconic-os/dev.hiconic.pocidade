<!-- help: security; revision: 1 -->
# Regole di accesso

## Valutazione delle regole {#evaluation}

Le regole seguono l’ordine: globali, poi del repository. Decide l’ultima corrispondente; negazione e specificità non hanno priorità automatica. Senza corrispondenza, accesso negato. Riordina trascinando o con Su/Giù.

## Destinatari {#audience}

Una regola può indicare più ruoli; ne basta uno. Tutti include gli anonimi e può abilitare consultazione o download pubblici. Gli identificatori tecnici dei ruoli non vengono tradotti.

## Azioni {#actions}

Seleziona operazioni consentite o negate insieme ai contenuti. Lettura e pubblicazione hanno permessi distinti. Un endpoint Maven pubblico non apre l’amministrazione. I rifiuti restituiscono motivi modellati.

---

### Argomenti correlati

[Filtri dei contenuti](filters.md) · [Repository](repositories.md) · [Risoluzione dei problemi](diagnostics.md)
