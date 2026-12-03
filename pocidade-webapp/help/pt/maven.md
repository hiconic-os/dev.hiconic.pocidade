<!-- help: maven; revision: 1 -->
# Acesso Maven por HTTP

## URLs dos repositórios {#urls}

A raiz Maven normalmente é `/maven/<repository>/`, configurável no deployment. O link Navegar mostra a URL real. A API administrativa é separada em `/api/v1/pocidade`; a aplicação usa Web-RPC.

## Navegação de diretórios {#browsing}

Diretórios oferecem HTML com coordenadas clicáveis. Peça JSON ou YAML por Accept, ou `?accept=application/json`. `?action=help` explica parâmetros e métodos. Arquivos compactados usam `action=archive`; cliques normais continuam baixando.

## Downloads e publicação {#downloads}

GET baixa, HEAD retorna cabeçalhos, PUT publica em repositórios nativos ou proxy graváveis e OPTIONS lista métodos. POST e DELETE retornam 405; exclua pela API administrativa. Downloads incluem hashes e cache disponíveis. Metadados têm validade menor que arquivos imutáveis.

Downloads anunciam `Accept-Ranges: bytes`. GET aceita um intervalo como `Range: bytes=0-1023`, `bytes=1024-` ou `bytes=-1024`. O resultado é 206 com Content-Range e Content-Length; um intervalo impossível retorna 416, `Content-Range: bytes */size` e uma Reason InvalidArgument. HEAD ignora Range. If-Range aceita um ETag forte correspondente; caso contrário retorna o arquivo completo com 200. Datas só valem para arquivos imutáveis. Unidades desconhecidas e intervalos múltiplos usam resposta completa. Checksums descrevem o arquivo inteiro. Um proxy sem cache baixa e verifica o arquivo inteiro primeiro. Exemplos curl estão em `/maven/?action=help`.

---

### Tópicos relacionados

[Repositórios](repositories.md) · [Arquivos e metadados](parts.md) · [Regras de acesso](security.md)
