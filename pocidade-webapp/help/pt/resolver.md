<!-- help: resolver; revision: 13 -->
# Resolução de dependências

## Entradas {#inputs}

Escolha repositório, percurso e escopo. Terminais usam `groupId:artifactId#version`, incluindo intervalos. Ctrl+Espaço oferece coordenadas conhecidas; setas e Enter selecionam. Classpath resolve para caminho de classes; grafo transitivo mostra análise mais ampla.

Tab estende as coordenadas até o maior prefixo comum dos resultados conhecidos. Se houver ambiguidade, as sugestões permanecem abertas; setas e Enter selecionam uma opção. Um resultado único é completado por inteiro. Resultados truncados não indicam unicidade. Expandir ou recolher um ramo preserva as linhas existentes e a posição de rolagem; apenas novas linhas visíveis são criadas.

Durante a resolução, o resolvedor atual fica protegido contra cliques e alterações pelo teclado. A indicação de carregamento aparece após um segundo; solicitações rápidas não fazem a máscara piscar.

A resolução é executada em segundo plano. Após uma breve espera, o painel mostra a fase atual, o número de dependências resolvidas e a atividade. Cancelar resolução solicita a interrupção; Cancelando permanece até o trabalhador concluir a limpeza. As outras abas continuam disponíveis. Abas do resolvedor ocultas pausam as consultas de estado e retomam quando selecionadas. O link da operação identifica a execução sem revelar o endereço do servidor.

O grafo é obtido após a conclusão. Quando o navegador o decodifica, a cópia do servidor é liberada. Se a transferência ou confirmação falhar, consultas autenticadas renovam uma curta retenção por inatividade. Um resultado abandonado expira automaticamente, normalmente após 60 segundos. Reinício, expiração ou liberação exigem nova resolução; o repositório e as dependências terminais permanecem no link. A API síncrona continua disponível.

Cada aba do resolvedor possui seu próprio escopo de atualização do repositório. A primeira resolução o abre; as seguintes reutilizam o mesmo escopo, inclusive com outros terminais ou opções. **Atualizar estado do repositório** abre um novo escopo e resolve novamente com as entradas atuais. Trocar o repositório descarta o escopo da aba. Outras abas têm escopos independentes; subabas de análise usam o grafo já carregado. O horário mostrado identifica quando o estado foi adquirido. É um contexto de atualização/cache, não um snapshot imutável do banco.

A validade do scope é separada da atualidade do repositório. Enquanto esta aba e a página do navegador estão visíveis, heartbeats renovam a validade antes de expirar, normalmente após cinco minutos. A renovação não atualiza metadados, não muda o horário de aquisição nem descarta o cache compilado. Abas ocultas pausam heartbeats. Se o scope expirar ou ficar inválido, a próxima resolução abre outro automaticamente; a ação não é bloqueada por isso. Uma rejeição do scope pelo servidor é tentada novamente uma vez com um scope novo. **Atualizar estado do repositório** continua forçando uma atualização imediata e nova resolução.

O indicador mede o tempo desde a atualização real: verde abaixo de um minuto, amarelo a partir de um, laranja a partir de cinco e vermelho a partir de quinze. O texto também informa a idade. Heartbeats não reiniciam essa idade. As cores indicam idade, não um snapshot nem uma garantia de que outros clientes não alteraram dados.

A conclusão de coordenadas agora tem etapas estruturais. Digite `com` e pressione Tab para ampliar o prefixo comum dos grupos; escolha um grupo terminado em `:` para listar seus artifacts. Propostas de artifacts terminam em `#`; depois aparecem as versões. Também é possível digitar um fragmento do nome sem grupo. Tab completa até a próxima ambiguidade, sem escolher arbitrariamente. Setas e Enter ou um clique escolhem explicitamente. Tab atravessa `:` e `#` automaticamente e continua por todos os níveis sem ambiguidade. Para apenas onde os candidatos diferem, mesmo dentro de um nome ou versão. Uma única coordenada completa é preenchida por inteiro. Ctrl+Space lista grupos mesmo no campo vazio. Escape fecha as propostas; depois Tab pode mudar o foco normalmente. Somente conteúdos conhecidos e autorizados são sugeridos, não todo o catálogo upstream. O prefixo comum considera todos os candidatos visíveis, mesmo quando o popup mostra apenas doze.

Campos estreitos mantêm artifact e versão visíveis fora da edição. A coordenada completa permanece como valor real e no tooltip; selecionar e copiar continua copiando tudo. Durante a edição, Home, End e rolagem horizontal funcionam normalmente. A conclusão posiciona o cursor após o texto inserido. Fragmentos de nomes sem grupo também são completados, mas ambiguidades devem ser restringidas ou selecionadas explicitamente.

O título e a ajuda ficam no painel de controles com borda discreta. Arraste o divisor entre controles e resultados ou use Esquerda/Direita, Home e End com foco nele. A largura é lembrada. Formulário, histórico de progresso e árvore mantêm suas próprias áreas de rolagem.

A ação de informação junto ao nó abre os detalhes numa caixa de diálogo. Escape ou Fechar regressa à árvore; selecionar a linha não abre os detalhes. O painel de progresso mantém o seu espaço nos controlos. O divisor entre o menu principal e a área de trabalho também permite ajuste com o rato ou teclado e guarda a largura.

O ícone de painel junto ao título oculta os controlos e o histórico, dando toda a largura ao grafo. O ícone no cabeçalho do resultado restaura o painel. Entradas, largura, progresso e ramos abertos são preservados, sem executar outra resolução.

## Opções do grafo {#graph}

Os badges ativam dependências, dependentes, pais e importações separadamente. Pais e importações normalmente estão desligados. Dependentes vêm da resolução carregada, não de todos os artefatos do servidor. Abra uma aba de nó sem resolver novamente.

## Opções de exibição {#display}

A coluna de dependência, groupId e scope ficam desativados por padrão. Ative os detalhes quando necessário. Os grupos continuam a aparecer automaticamente para distinguir identidades ou explicar uma realocação.

A coluna de artefato mostra a solução; a dependência opcional mostra versão solicitada e diferenças de identidade. groupId pode ser oculto salvo para distinguir. Mudanças de exibição preservam expansão. Remover tipos de ligação recolhe a árvore aos inícios.

## Filtro da resolução {#filter}

Toda análise com várias entradas iniciais tem seu próprio filtro local, incluindo Terminais, Resultados e Conflitos. Uma única raiz dispensa o filtro de lista. O contador mostra raízes correspondentes / total; relações expandidas continuam completas. Cada aba preserva sua consulta. O estado dos metadados mostra segundos, depois minutos, a hora após uma hora e data e hora após um dia. A cor continua indicando a idade desde a atualização real dos metadados; o instante exato aparece no tooltip.

- Texto simples, como `core`, procura em groupId, artifactId e versão, sem distinguir maiúsculas.
- Abreviações CamelCase correspondem aos segmentos do nome: `GCA` encontra `gm-core-api`; `RMo` encontra `resource-model`. Cada maiúscula inicia o próximo segmento separado por hífen, seguindo a ideia do quick-import do Eclipse.
- `*` representa qualquer quantidade de caracteres; `?` um caractere. Padrões abrangem o campo inteiro: `*core*`, `com.braintribe.*:GCA#2.*`.
- `group:artifact#version` limita os campos separadamente. Campos vazios não restringem: `:GCA`, `#2.*`, `com.braintribe.gm:`. Texto simples dentro de um campo corresponde a uma parte do valor; curingas e CamelCase seguem as regras acima.
- Termos separados por espaços devem corresponder **todos**: `braintribe core #2.*`.
- Aspas simples exigem o valor exato do campo: `'gm-core-api'`.
- Escape ou o botão de limpar remove o filtro. Opções do grafo e ramos expandidos são preservados.

O painel de progresso tem tamanho estável e barra de rolagem própria. Acompanha novas entradas enquanto o **Bloqueio de rolagem** estiver desativado; desbloquear leva à entrada mais recente. A duração total e as durações das etapas avançam durante a execução e ficam fixas ao terminar. A conclusão com Tab também aguarda uma consulta pendente de coordenadas; não é preciso pressionar novamente.

Etapas concluídas mostram apenas nome, estado e duração. O tooltip da etapa contém contadores e a última dependência concreta; o progresso ativo continua visível. Abas de análise são criadas no primeiro uso e mantidas depois, preservando filtros, opções, ramos expandidos e posição de rolagem sem nova resolução.

---

### Tópicos relacionados

[Pesquisa de artefatos](search.md) · [Arquivos e metadados](parts.md) · [Solução de problemas](diagnostics.md)
