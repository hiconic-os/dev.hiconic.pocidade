<!-- help: security; revision: 1 -->
# Regras de acesso

## Avaliação de regras {#evaluation}

As regras seguem de cima para baixo: globais, depois do repositório. A última correspondente decide; negação e especificidade não têm prioridade automática. Sem correspondência, acesso negado. Ordene arrastando ou com as setas.

## Público {#audience}

Uma regra pode listar vários papéis; qualquer um basta. Todos inclui acesso anônimo e permite navegação ou downloads públicos. Identificadores técnicos de papéis não mudam com o idioma.

## Ações {#actions}

Selecione operações permitidas ou negadas junto ao seletor de conteúdo. Leitura e publicação têm direitos distintos. Um endpoint Maven público não abre a administração. Requisições negadas retornam motivos modelados.

---

### Tópicos relacionados

[Filtros de conteúdo](filters.md) · [Repositórios](repositories.md) · [Solução de problemas](diagnostics.md)
