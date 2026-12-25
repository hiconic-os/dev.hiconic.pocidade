<!-- help: operations; revision: 12 -->
# Operações de repositório

## Sincronização {#sync}

A sincronização exige reflexão de artefatos e partes do upstream. Importa versões selecionadas e verifica payloads com hashes do inventário ou HTTP, usando um arquivo de checksum como alternativa. Checksums são virtuais; assinaturas permanecem partes reais. Até cinco partes são transferidas em paralelo. Inventários GitHub usam páginas GraphQL persistidas com contadores visíveis.

## Transferência {#takeover}

Mova os publicadores para Pocidade e interrompa publicações upstream antes da incorporação. Reflexão completa e verificação final são obrigatórias. O repositório vira nativo mantendo nome, URL, permissões e conteúdo. Um agendamento de sincronização incompatível é desativado.

## Controle de operações {#control}

Abra uma operação pela lista do repositório ou pelo monitor global. A aba própria mostra entrada imutável, atividade, seleção e diagnóstico. O diário mantém contadores, progresso e causas modeladas. Pausar preserva checkpoints; cancelar encerra novas tarefas e conclui a limpeza de payload necessária. Leases no banco permitem retomada após reinício entre réplicas. Uma nova execução com as mesmas entradas é editável. Excluir histórico não exclui o conteúdo do repositório.

Uma operação interrompida retoma a mesma etapa do ponto salvo. Seleção, listas de partes e transferências verificadas são preservadas; páginas salvas do GitHub podem ser restauradas localmente sem repetir a consulta remota. Antes da retomada mostra trechos anteriores da mesma operação, não novas operações. Uma pausa manual continua pausada. Executar novamente abre uma nova execução editável com os mesmos parâmetros. Em janelas estreitas, alterne entre parâmetros e progresso.

## Exclusão por regras {#delete}

A exclusão atua no armazenamento local de repositórios nativos ou proxy, não nos delegates de composites ou bases de views. Primeiro calcula uma seleção paginada e aguarda confirmação manual. Permissões são verificadas para cada versão e parte. Conteúdo alterado interrompe a execução. Registros são removidos em lotes e payloads sem referências são liberados; compartilhados permanecem. Um proxy pode buscar novamente os arquivos. Exclusão agendada ativada explicitamente não aguarda confirmação interativa.

A seleção salva usa uma tabela compacta, filtro e paginação infinita. Links abrem o detalhe normal do artifact. A ação de interrogação abre os motivos em um diálogo separado com a regra salva, sem expandir todas as linhas. Consultar, filtrar ou paginar não recalcula a seleção para exclusão.


A limpeza da origem tem uma aba própria no repositório proxy. Ela exclui versões remotas e mantém o cache local. Configure credenciais administrativas separadas: as credenciais de leitura nunca são usadas para excluir. O chamador também precisa da permissão `deleteUpstream` para cada versão selecionada. A regra seleciona o que EXCLUIR; proteja versões com exclusões, por exemplo `groupId is "com.example" and not latest("#.#~")`. A família do próprio artifact-index é sempre excluída.

Uma execução manual congela a seleção e aguarda confirmação. Retomar conserva essa seleção. GitHub usa o catálogo GraphQL completo e identificadores REST estáveis. Pocidade delega seleções exatas limitadas a operações remotas idempotentes. Maven genérico exige artifact-index declarado completo e HTTP DELETE no diretório da versão; alterações de metadados exigem ETags fortes e gravações condicionais. Capacidades não suportadas causam falha, sem tentar exclusões alternativas.

A manutenção de metadados é agrupada por artefato. GitHub e Pocidade mantêm seus próprios metadados Maven; no Maven genérico são corrigidas as listas de versões e os arquivos de checksum. Um artifact-index configurado recebe entradas de exclusão. Reparos pendentes são persistidos e impedem remover o histórico ou executar outra operação no repositório até a retomada bem-sucedida. Cancelar interrompe novas exclusões e conclui reparos necessários; pausa e desligamento preservam a continuação. Exclusão local e limpeza da origem têm agendamentos separados. Execuções automáticas dispensam confirmação interativa.

## Organização do espaço de trabalho {#workspace}

Gerenciar abre uma aba principal independente por repositório, com configuração, acesso, sincronização e exclusão. Cada seção oferece regra, agendamento e lista de operações com links. Executar abre a página concreta e inicia; exclusões manuais ainda aguardam confirmação após análise. Execuções avulsas começam na etapa de entrada sem mudar padrões. Regra vazia seleciona todo conteúdo correspondente. Operações é o monitor global. Maven e NPM têm áreas distintas; não existe Overview separado.

## Agendamentos e histórico {#schedule}

Regra escolhe conteúdo; agendamento escolhe quando; operação registra uma execução. O diálogo aceita intervalos, horários diários e dias semanais com fuso IANA. Desativar mantém configurações. Datas perdidas geram no máximo uma recuperação; trabalho pendente adia o início. Mudanças de horário de verão não duplicam execuções. A criação da operação e o avanço do agendamento são atômicos entre réplicas. As funções do autor são delegadas, mas permissões atuais são verificadas.

Execuções manuais permanecem até exclusão explícita. Automáticas copiam seus prazos ao nascer: 30 dias para sucesso, 90 para falha e 30 para cancelamento. A contagem começa na conclusão; alterações futuras não são retroativas. Manter histórico impede expiração. Operações ativas, pausadas ou com limpeza pendente nunca são removidas automaticamente. A limpeza em lotes remove apenas histórico e checkpoints.

[Rules](selection-rules.md) · [Parts](parts.md)


Na exclusão local de um repositório Maven nativo, o diálogo de agendamento também permite selecionar uma política de limpeza salva para esse repositório. A regra escolhe candidatos; a política protege versões mais recentes, marcadores de release e views configuradas. A execução imediata utiliza ambas as configurações; a exclusão avulsa começa de forma independente. Cada execução agendada congela a política atual e reavalia as fontes de proteção, sem confirmação interativa. Uma política ausente ou view obrigatória não resolvida interrompe a limpeza. Políticas referenciadas não podem ser excluídas nem mudar de destino até serem removidas do agendamento. Execuções existentes mantêm seus snapshots. Um agendamento com erro ainda pode ser desativado.

## Importação de dependências {#dependency-import}

Escolha origem (inclusive um composite), destino com armazenamento e coordenadas terminais. Uma origem Remote acessa o upstream sem armazenamento local; novos repositórios Remote são restritos a administradores. O import usa um percurso de download fixo como Jinni, sem redução de conflitos de classpath. Por padrão runtime inclui compile e runtime, sem dependências opcionais. compile inclui também provided; test inclui compile e test. Os escopos selecionados se combinam. Parents, BOMs importados e relocações permanecem incluídos. Isso evita percorrer integrações de teste e opcionais sem limites. A reflexão inclui arquivos convencionais e nomes livres; especificações de partes vazias descobrem todas as partes.

O processo resolve uma vez e salva análise modelada comprimida, versões concretas, hashes de POM e manifesto de partes. As abas são Terminals, Solutions, Licenças e Identificações de partes. Clashes, Unresolved e Incomplete só aparecem com conteúdo. Usuários de licenças ou partes abrem uma aba de artefatos. Os links abrem a origem antes da conclusão e o destino depois. Badges e filtros limitam a exibição; Atividade mantém o registro separado.

Antes da confirmação, caixas de seleção de artefatos e Excluir subárvore reduzem o import. A subárvore segue dependências, parents e imports, podendo excluir dependências compartilhadas; um aviso indica que o resultado pode ficar incompleto. Desmarque um tipo como :jar.sigstore.json para excluí-lo de todos os artefatos; POMs permanecem para os selecionados. Redefinir seleção restaura tudo. Alterações são salvas imediatamente com revisão no servidor, sem resolver intervalos novamente. A confirmação bloqueia a seleção. Badges mostram arquivos existentes sobre planejados na preparação; a transferência verifica novamente.

Licenças distinguem permissiva, copyleft, restrita, proprietária, desconhecida e ausente. A declaração herdada mais próxima mantém sua origem. Várias licenças não implicam AND ou OR. Expectativas pedem revisão, código aberto ou licença permissiva; dúvidas exigem confirmação, não proibição definitiva. São auxílio, não aprovação jurídica. Ausências preservam resultados acessíveis e Reasons. Arquivos existentes são ignorados; hashes conflitantes e corrupção continuam erros. Até cinco partes transferem em paralelo com verificação. Retomar preserva arquivos, versões e seleção. Remover o histórico apaga recursos de análise e manifestos próprios, nunca artefatos importados.


O diagnóstico de transferência fica na aba Diagnóstico da operação: tempos agregados, estados HTTP e fontes de checksum. Os tempos paralelos e aninhados se sobrepõem. Versões vazias permanecem como avisos na seleção; o pré-carregamento continua, mas a aquisição fica bloqueada até a resolução.
