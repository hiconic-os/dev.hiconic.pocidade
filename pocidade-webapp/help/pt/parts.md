<!-- help: parts; revision: 1 -->
# Arquivos e metadados

## Arquivos {#files}

Uma versão lista partes em tabela; a ordem natural coloca POM primeiro. Classificador e tipo também representam nomes literais não conformes, diferenciados visualmente. Selecionar uma linha mostra detalhes. Links normais baixam o arquivo.

## Prévia {#preview}

Prévias incluem XML colorido. ZIP e JAR listam entradas e permitem ver textos suportados ou baixá-los individualmente. Entradas binárias exigem download. Prévias e inventários grandes podem ser limitados com aviso.

## Somas de verificação {#checksums}

Somas aparecem nos detalhes. Arquivos MD5, SHA-1, SHA-256 e SHA-512 são gerados dos hashes armazenados, sem duplicação. Envios desses arquivos validam o conteúdo base. Assinaturas `.asc` continuam arquivos independentes.

## Metadados Maven {#metadata}

Selecione o artefato sem versão para ver o primeiro `maven-metadata.xml`. Metadados por versão ficam nos arquivos dela. Pocidade mantém metadados e incorpora envios; compostos unem delegados. Metadados são mutáveis e usam cache diferente das partes imutáveis.

---

### Tópicos relacionados

[Pesquisa de artefatos](search.md) · [Acesso Maven por HTTP](maven.md) · [Resolução de dependências](resolver.md)
