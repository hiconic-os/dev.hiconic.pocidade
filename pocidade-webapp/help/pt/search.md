<!-- help: search; revision: 5 -->
# Pesquisa de artefatos

## Pesquisar {#query}

Os filtros ficam à esquerda e os resultados à direita, como no resolvedor. Arraste o separador para ajustar os painéis. Oculte os controles para ampliar os resultados; os filtros e resultados são preservados. Cada painel rola de forma independente.

Pesquise grupo, artefato ou versão, opcionalmente em um repositório. Resultados respeitam suas permissões. Proxies encontram conteúdo em cache ou enviado localmente, não todos os arquivos desconhecidos da origem.

## Seleção de repositório {#repositories}

Os campos de repositório também permitem digitar com sugestões de nomes. Tab ou Enter completa um prefixo inequívoco; páginas incompletas nunca indicam unicidade. A seleção concreta aceita apenas repositórios conhecidos do tipo adequado. O seletor continua disponível para filtrar e percorrer listas maiores. O filtro de pesquisa também aceita padrões livres.

Deixe o filtro vazio para pesquisar todos os repositórios armazenados. Digite um nome exato ou um padrão para o nome inteiro: * corresponde a qualquer sequência e ? a um caractere. O seletor ao lado permite escolher um repositório Maven existente. O diálogo filtra por trecho do nome ou padrão e carrega mais páginas ao rolar. A seleção altera apenas o campo; Pesquisar aplica o filtro. Escape ou Cancelar mantém o valor anterior. As permissões continuam valendo e as views mantêm suas restrições de versão.

## Regras de pesquisa salvas {#rules}

Escolha uma regra salva no seletor do formulário e aplique Pesquisar. O diálogo compartilhado permite editar ou criar regras; sem regra remove o filtro. A regra fica na URL e permanece ao alternar resultados agrupados ou versionados. Ela usa versões visíveis já conhecidas localmente; latest é calculado antes do texto e dos filtros de coordenadas. Uma regra local escolhe seu repositório. Regras baseadas em views exigem um repositório concreto. Regras de pesquisa não concedem direitos de conteúdo.

## Resultados {#results}

Escolha artefatos agrupados com versões ou uma linha por versão. A rolagem carrega mais páginas. Selecionar um artefato sem versão mostra metadados; abrir uma versão leva aos arquivos. Cabeçalhos alteram a ordenação.

## Abas da área de trabalho {#tabs}

Use + ao lado da pesquisa Maven para outra pesquisa independente. Links de artefatos e resolução abrem abas adicionais preservando resultados. O divisor ajusta resultados e detalhes sem rolar as abas externas.

---

### Tópicos relacionados

[Arquivos e metadados](parts.md) · [Resolução de dependências](resolver.md)
