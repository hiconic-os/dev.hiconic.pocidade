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

**Onde se gere o acesso?** As regras globais são aplicadas automaticamente antes das regras de cada repositório. As políticas reutilizáveis são apenas blocos: guardá-las não ativa permissões. Sem repositório definido, estão disponíveis em todo o lado; com repositório, apenas nesse. As referências permanecem ligadas; as cópias são independentes. Grupos nomeados organizam a mesma ordem de avaliação; grupos vazios não têm efeito. O modelo «Permitir tudo» permite também publicar, eliminar e gerir anonimamente. Não termina a avaliação; regras posteriores podem substituí-lo. Publicar inclui carregar partes de artefactos.

A biblioteca distingue **Blocos guardados** de **Exemplos incluídos**. A diferença é de utilização: regras e grupos guardados podem ser referenciados ou copiados; exemplos são pontos de partida para cópias. O seletor mostra primeiro uma pré-visualização sem edição. Nova regra e Novo grupo abrem editores distintos. Uma regra individual tem formulário próprio, sem grupo artificial. Editar uma regra de um grupo abre outro nível: Aplicar devolve as alterações ao rascunho do grupo; Cancelar descarta-as. Adaptar cópia só altera o valor a inserir, não o bloco guardado. Cópias não guardadas não podem ser referenciadas.

---

### Tópicos relacionados

[Filtros de conteúdo](filters.md) · [Repositórios](repositories.md) · [Solução de problemas](diagnostics.md)
