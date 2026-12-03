<!-- help: proxy; revision: 4 -->
# Repositórios proxy

## URL de origem {#upstream}

Informe a URL raiz Maven, não um arquivo. Arquivos ausentes são buscados e armazenados sob demanda. A pesquisa conhece conteúdo em cache e envios locais, não todos os arquivos desconhecidos da origem.

Escolha o **Acesso ao upstream** independentemente da fonte de alterações. **Maven HTTP** usa o acesso Maven padrão. **GitHub Packages** habilita a reflexão pela API GitHub; proprietário e repositório devem corresponder à URL Maven. **Pocidade API** requer o endpoint da API e o nome do repositório. A fonte de alterações define a atualização, não as APIs disponíveis. As configurações existentes são migradas; ao criar um proxy, uma URL GitHub sugere o tipo de acesso correspondente.

## Credenciais da origem {#credentials}

Ao criar um proxy, ative opcionalmente **Definir credenciais** e informe usuário e senha ou token. Um único salvamento cria o repositório e as credenciais atomicamente. A API nunca retorna senhas. Em proxies existentes, use o diálogo confidencial separado; uma substituição vazia mantém o segredo. Ao converter um repositório nativo existente, salve primeiro a nova natureza.

## Fonte de alterações {#freshness}

O acesso Pocidade usa automaticamente sua API de cursor. Outras fontes podem usar artifact-index ou janelas de atualização. Um índice parcial informa mudanças sem excluir entradas ausentes. Metadados selados não são atualizados normalmente.

Um artifact-index completo determina automaticamente a responsabilidade do repositório: artefatos ausentes não são solicitados a esse upstream. Publicações locais continuam disponíveis. Marque um índice parcial como apenas de alterações; ele não deve excluir artefatos desconhecidos. Filtros explícitos podem restringir ainda mais a responsabilidade.

---

### Tópicos relacionados

[Sincronização e transferência](operations.md) · [Filtros de conteúdo](filters.md) · [Acesso Maven por HTTP](maven.md)
