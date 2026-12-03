<!-- help: cleanup; revision: 1 -->
# Prévia de limpeza

## Políticas de limpeza {#rules}

Salve uma política nomeada para um repositório Maven nativo. Os campos de grupo e artefato usam expressões regulares de correspondência completa; campos vazios incluem tudo. O intervalo limita os candidatos. A proteção da versão mais recente considera cada linha principal ou secundária, inclusive fora do intervalo. A idade mínima usa o envio mais recente conhecido de uma parte. Publicações incompletas e marcadores de release selecionados ficam protegidos.

## Fontes de proteção {#sources}

As views relacionadas são encontradas pelo grafo de repositórios. Escolha release, desenvolvimento ou todas as qualidades; views sem qualidade declarada continuam incluídas por precaução. Repositórios de view explícitos acrescentam proteção. Artefatos de views históricas podem ser informados com repositório base, dependências, qualidade e mapeamentos sem criar outro endpoint. As views necessárias são resolvidas novamente. Definições, locks e filtros efetivos protegem versões físicas. Falhas tornam indeterminadas as versões sem outra proteção.

## Resultados {#results}

Apenas prévia: nenhum artefato ou arquivo é excluído. Cada execução abre uma nova aba e salva um retrato imutável com política e motivos de proteção. Filtre por decisão ou coordenada, ordene e carregue páginas adicionais. Selecione uma linha para ver os motivos; os links abrem abas normais de artefatos. O tamanho referenciado não é espaço liberável, pois conteúdos podem ser compartilhados. A leitura é paginada e cada prévia aceita até 10.000 versões selecionadas. Restrinja a política para volumes maiores. Agendamento e exclusão ainda não estão disponíveis.

---

[Visões de repositório](views.md) · [Repositórios](repositories.md)
