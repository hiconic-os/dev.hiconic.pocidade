<!-- help: security; revision: 1 -->
# Regras de acesso

## Avaliação de regras {#evaluation}

Apenas as regras configuradas explicitamente no repositório são avaliadas de cima para baixo. A última correspondente decide; negação e especificidade não têm prioridade automática. Sem correspondência, o acesso é negado.

Utilizadores com um papel de administração configurado podem sempre corrigir estas definições. O acesso ao conteúdo e as operações continuam a exigir regras correspondentes.

## Público {#audience}

Uma regra pode listar vários papéis; qualquer um basta. Todos inclui acesso anônimo e permite navegação ou downloads públicos. Identificadores técnicos de papéis não mudam com o idioma.

## Ações {#actions}

Selecione operações permitidas ou negadas junto ao seletor de conteúdo. Leitura e publicação têm direitos distintos. Um endpoint Maven público não abre a administração. Requisições negadas retornam motivos modelados.

Os grupos seguem a ordem indicada, incluindo grupos aninhados e referências. Uma regra que não corresponde abstém-se. Uma regra terminal correspondente termina toda a avaliação. As condições usam a linguagem de seleção comum com comparações diretas de coordenadas e partes; `latest` e `requiredByViews` não estão disponíveis. A verificação de acesso explica as decisões antes de guardar.

A leitura delegada requer consentimento da origem para o consumidor específico e ativação no delegate do composite ou base da view. Aplica-se apenas à navegação e download, nunca à publicação, eliminação ou gestão. O consentimento não se propaga automaticamente por outros delegates.

**Biblioteca e composição:** Sem regra correspondente, o acesso é negado. Grupos partilhados só se aplicam quando referenciados explicitamente. Sem âmbito de repositório, uma definição fica disponível em todo o lado, sem aplicação automática. Adicionar abre um único diálogo com páginas empilhadas e percurso de navegação. A seleção oferece novas regras, novos grupos, exemplos e definições guardadas na mesma lista. Definições guardadas inserem referências; exemplos inserem cópias independentes. Novas regras e grupos começam como rascunhos locais. Um grupo pode abrir novamente a seleção no mesmo diálogo. Voltar descarta apenas os rascunhos abandonados após confirmação, preservando a página anterior. Guardar cópia na biblioteca cria um bloco reutilizável e mantém a regra local independente. Permitir tudo inclui publicação, eliminação e gestão anónimas, sem terminar a avaliação.

O grupo aberto já é o contexto da página e não aparece novamente como raiz. Isto também se aplica às regras do repositório. A lista começa nos seus membros. Adicionar regra aponta sempre para o grupo aberto, independentemente da seleção. Para adicionar num subgrupo, abra-o primeiro para edição.

---

### Tópicos relacionados

[Filtros de conteúdo](filters.md) · [Repositórios](repositories.md) · [Solução de problemas](diagnostics.md)

Selecione papéis no catálogo ativo da plataforma, com pesquisa e paginação. O servidor verifica novamente as associações ao guardar. A entrada manual exige aceitar o aviso: o nome não é verificado e poderá conceder acesso quando o papel for introduzido. Nenhum papel é criado. Etiquetas manuais permanecem assinaladas; selecionar um papel conhecido verifica a associação. Papéis removidos aparecem como desconhecidos. Associações livres anteriores são migradas uma vez como manuais. É uma verificação por nome entre armazenamentos independentes, não uma chave estrangeira ou renomeação automática.
