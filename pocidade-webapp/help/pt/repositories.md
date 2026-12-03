<!-- help: repositories; revision: 4 -->
# Repositórios

## Tipos de repositório {#types}

Repositórios nativos armazenam arquivos. Proxies também aceitam envios e buscam arquivos ausentes na origem. Compostos delegam em ordem; visões restringem um repositório base. Delegações podem se aninhar, mas ciclos são rejeitados.

## Configuração {#configure}

Crie um nome estável, escolha o tipo e salve. Configuração e regras usam abas separadas. Salvar fica fora da área rolável. Credenciais de origem são administradas separadamente e salvas imediatamente.

**Usar cache local de arquivos** armazena conteúdo em cada réplica, independentemente do armazenamento. Vale a configuração do repositório físico proprietário; composites e views usam essa configuração. Salve as alterações com Salvar repositório. Capacidade, diretório e acessos simultâneos ao armazenamento são configurados na aplicação. O conteúdo é verificado antes de entrar no cache; arquivos completos podem sobreviver a reinícios. Sem cache, a transmissão usa diretamente o armazenamento, com o mesmo limite de acesso.

O cache registra acertos e falhas em estatísticas limitadas em memória, que perdem peso com o tempo. O primeiro acesso não é armazenado. Conteúdo reutilizado pode ser gravado durante o download, sem cópia completa prévia. Com pouco espaço, a substituição exige benefício claramente maior. Downloads ativos e gravações reservadas entram no orçamento. Sem espaço ou com falha de gravação, a entrega continua pelo armazenamento. Falhas de cache em intervalos mantêm a consulta por intervalo.

## Excluir {#delete}

Excluir exige repositório vazio e sem referências de outros repositórios. Recusas aparecem como notificação com motivo detalhado no registro. Esta tela não oferece retenção automática nem agendamento de limpeza.

Crie repositórios pela ação na aba Repositórios. **Gerenciar** abre configuração, regras de acesso e sincronização. O estado de salvamento cobre configuração e acesso; credenciais e regra de sincronização são salvas imediatamente e de forma independente. Fechar um formulário sem alterações não pede confirmação; alterações pendentes exigem confirmação antes do descarte.

---

### Tópicos relacionados

[Repositórios proxy](proxy.md) · [Repositórios compostos](composite.md) · [Regras de acesso](security.md)

## Caches de memória {#caches}

Os caches mantêm estruturas dos repositórios e documentos analisados; o armazenamento persistente continua sendo a fonte de verdade. O carregamento sob demanda é o padrão. Administradores podem limpar um repositório com seus delegados ou todos. A opção de réplicas notifica outras instâncias. Documentos analisados compartilhados afetam todos os repositórios e só são descartados quando selecionados. Após uma limpeza manual, os escopos de resolução reconstroem seu estado local. A configuração oferece carregamento desativado, sob demanda, estrutural ou completo, com capacidade limitada.
