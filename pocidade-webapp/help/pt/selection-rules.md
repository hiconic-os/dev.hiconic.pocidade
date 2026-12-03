<!-- help: selection-rules; revision: 2 -->
# Regras de seleção

## Gestão de regras {#manage}

Gerencie regras nomeadas na aba do workspace. O diálogo de seleção usa o mesmo editor e permite criar regras. Chave, nome e descrição explicam a regra. Salve antes de selecionar; crie uma cópia para uma variação independente.

## Âmbito da regra {#scope}

Uma regra é global ou pertence a um repositório. Regras locais referenciam regras globais ou do mesmo repositório. Regras globais referenciam globais. O repositório usado na avaliação é escolhido separadamente. Para mudar o âmbito, crie uma cópia.

## Expressão {#expressions}

Combine com and, or, not e parênteses. Os campos são groupId, artifactId e version. Use is ou matches para texto e in para versões. groupId matches "foo.bar.*" seleciona subgrupos diretos; "foo.bar.**" inclui níveis mais profundos. Ambos excluem foo.bar. latest("#.#~") seleciona a versão mais recente por intervalo secundário e artefato. latest("1.1~") e latest("[1.0,2.0)") usam intervalos concretos. Padrões com qualificadores ainda não estão definidos.

## Referências de regras {#references}

Use @name, @global/name ou @repo/name. Nomes ambíguos são rejeitados. Referências usam identidades estáveis e sobrevivem à renomeação. Ciclos e exclusão de regras referenciadas são bloqueados. A aba de usos mostra referências diretas salvas.

## Prévia {#preview}

A prévia avalia versões já conhecidas. Todos os operandos usam o mesmo inventário; condições de versão não alteram os vencedores de latest. requiredByViews confirma candidatos pelo part repositoryview.yaml e pode buscar definições. Seleciona versões conhecidas correspondentes e referências de definição. Esta prévia não é um inventário completo do upstream nem uma importação.

Os candidatos de `requiredByViews(artifactId matches "*-view" or artifactId matches "*-release", quality: "release")` são escolhidos independentemente no inventário completo. O descritor confirma a natureza; a qualidade aceita `any`, `release` ou `development`. Definições e dependências de views são avaliadas sem os filtros normais de conteúdo. Só depois o conjunto é combinado com a regra externa, por exemplo `groupId is "com.braintribe.gm" and (latest("#.#~") or requiredByViews(artifactId matches "*-release", quality: "release"))`. Assim a seleção inclui a última versão de cada linha minor e as versões exigidas pelos releases, dentro do grupo solicitado.

---

[Prévia de limpeza](cleanup.md) · [Visões de repositório](views.md)

`requiredByViews(...)` inclui os próprios artefatos das views, suas definições transitivas e os descritores parent/BOM necessários para reconstruí-las, além das versões selecionadas pelos filtros. Não é preciso criar um repositório de view. Uma regra de exclusão como `not requiredByViews(artifactId matches "*-release", quality: "release")` preserva essas views de release junto com seu conteúdo. As condições booleanas externas continuam valendo; a proteção de marcadores de release é uma configuração separada.
