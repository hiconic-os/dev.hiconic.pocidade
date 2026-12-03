<!-- help: diagnostics; revision: 2 -->
# Solução de problemas

## Notificações e motivos {#reasons}

Falhas geram notificações temporárias. Abra o registro para as últimas 100 notificações desta visita, com detalhes técnicos dos motivos. Falta de credenciais ou direitos administrativos leva à tela de login, sem expor a aplicação.

Falhas conhecidas recebem uma mensagem clara ou tratamento específico: credenciais expiradas levam ao login, e erros de sintaxe das regras ficam no editor. Falhas desconhecidas mostram inicialmente apenas a primeira mensagem. Abra os detalhes técnicos para inspecionar os tipos e toda a árvore de causas. A apresentação é usada em solicitações, operações e nós da resolução.

## Recuperação {#recovery}

Em conflito de revisão, recarregue antes de tentar para não sobrescrever outro administrador. Em operação falha, corrija e retome. Após mudar origem ou restrições, inicie nova operação; arquivos já armazenados continuam reutilizáveis.

## Inspeção {#inspection}

API Explorer expõe requisições modeladas para experimentar. Explorer permite a administradores autorizados inspecionar dados além das telas. Use `?action=help` no endpoint Maven para controles HTTP e o resolvedor para raciocínio de dependências.

---

### Tópicos relacionados

[Sincronização e transferência](operations.md) · [Regras de acesso](security.md) · [Arquivos e metadados](parts.md)
