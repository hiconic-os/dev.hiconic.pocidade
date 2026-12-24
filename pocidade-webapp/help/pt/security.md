<!-- help: security; revision: 1 -->
# Regras de acesso

## Avaliação de regras {#evaluation}

As regras seguem de cima para baixo: globais, depois do repositório. A última correspondente decide; negação e especificidade não têm prioridade automática. Sem correspondência, acesso negado. Ordene arrastando ou com as setas.

## Público {#audience}

Uma regra pode listar vários papéis; qualquer um basta. Todos inclui acesso anônimo e permite navegação ou downloads públicos. Identificadores técnicos de papéis não mudam com o idioma.

## Ações {#actions}

Selecione operações permitidas ou negadas junto ao seletor de conteúdo. Leitura e publicação têm direitos distintos. Um endpoint Maven público não abre a administração. Requisições negadas retornam motivos modelados.

As sequências são avaliadas por ordem, incluindo sequências aninhadas e referências. Uma regra sem correspondência não decide. A última regra correspondente prevalece, exceto quando uma regra terminal interrompe toda a avaliação. As políticas nomeadas podem ser referenciadas ou copiadas; as referências internas mantêm-se. Os modelos são pontos de partida editáveis, não dados sincronizados. As condições usam a linguagem de seleção partilhada para coordenadas e partes. `latest` e `requiredByViews` não estão disponíveis para acesso. Use o teste de acesso antes de guardar.

A leitura delegada requer consentimento da origem para o consumidor específico e ativação no delegate do composite ou base da view. Aplica-se apenas à navegação e download, nunca à publicação, eliminação ou gestão. O consentimento não se propaga automaticamente por outros delegates.

---

### Tópicos relacionados

[Filtros de conteúdo](filters.md) · [Repositórios](repositories.md) · [Solução de problemas](diagnostics.md)
