# Contrato da API para o frontend

Este documento descreve o contrato implementado no backend para orientar a construção do frontend. Foi conferido com os controllers e DTOs da API; em caso de divergência, o código-fonte é a referência. A API cobre os fluxos de autenticação, cadastros, ciclos, lançamentos, dashboard e relatórios/exportações. A fase B11 (deploy) está fora do escopo atual e permanece adiada.

## Convenções gerais

- Prefixo: `/api/v1`.
- JSON em UTF-8. Datas de calendário usam `YYYY-MM-DD`; instantes usam ISO-8601 UTC, por exemplo `2025-03-10T12:30:00Z`.
- Valores monetários nas respostas de cadastros, ciclos, lançamentos e dashboard são strings com duas casas decimais, por exemplo `"125.50"`. Valores monetários enviados em requests são números decimais JSON.
- IDs são UUIDs em strings.
- Rotas, exceto `/api/v1/auth/**`, exigem `Authorization: Bearer <accessToken>`.
- A API é stateless. O access token deve ser enviado no header em cada chamada protegida.
- Respostas incluem `X-Request-Id`. O cliente pode enviar um ID ASCII de 8 a 64 caracteres (`A-Z`, `a-z`, `0-9`, hífen); se inválido ou ausente, o servidor gera um. CORS expõe esse header, `Content-Disposition` e `Retry-After`.
- CORS aceita as origens configuradas no backend, permite credenciais e os métodos `GET`, `POST`, `PUT`, `PATCH`, `DELETE` e `OPTIONS`. O frontend precisa usar uma origem configurada.

## Sessão, autenticação e cookies

`POST /auth/register`, `/auth/verify-email`, `/auth/login`, `/auth/refresh` e `/auth/google` criam ou atualizam a sessão. As respostas de sessão incluem `accessToken` e `expiraEm`; o refresh token não é enviado no JSON: ele fica no cookie `refresh_token` (HttpOnly, SameSite=Strict, path `/api/v1/auth`, Secure conforme configuração do backend, validade de 30 dias). O servidor também define `sessao_ativa` (não HttpOnly) para sinalizar a sessão à interface; não o use como credencial.

Chamadas de refresh devem incluir cookies (`credentials: "include"` no Fetch ou `withCredentials: true` no Axios). O browser envia o cookie HttpOnly; o frontend não deve tentar lê-lo. Um access token deve, preferencialmente, permanecer apenas em memória e ser renovado por `POST /auth/refresh`. O endpoint de refresh valida `Origin` quando o header está presente.

| Método e rota | Request | Resposta |
|---|---|---|
| `POST /auth/register` | `{ "nome", "username", "email", "senha" }` | `201 { "email" }`; envia código de verificação por e-mail. |
| `POST /auth/verify-email` | `{ "email", "codigo" }` (`codigo` com 6 dígitos) | `200 { "accessToken", "expiraEm" }` e cookies de sessão. |
| `POST /auth/resend-code` | `{ "email" }` | `202`, sem body. |
| `POST /auth/login` | `{ "identificador", "senha" }`; identificador pode ser username ou e-mail | `200 { "accessToken", "expiraEm" }` e cookies de sessão. |
| `POST /auth/refresh` | Sem body; requer cookie `refresh_token` | `200 { "accessToken", "expiraEm" }`; rotaciona os cookies. |
| `POST /auth/logout` | Sem body | `204`; revoga a família do refresh token e limpa os cookies. |
| `POST /auth/forgot-password` | `{ "email" }` | `202`, sem body. A resposta não indica se a conta existe. |
| `POST /auth/reset-password` | `{ "email", "codigo", "novaSenha" }` | `204`, sem body; revoga as sessões anteriores. |
| `POST /auth/google` | `{ "idToken" }` | `200 { "accessToken", "expiraEm", "novoUsuario", "cicloConfigurado" }` e cookies de sessão. |
| `GET /auth/username/disponivel?valor=...` | — | `200 { "disponivel": true }`. |
| `GET /auth/username/sugestao?nome=...` | — | `200 { "username": "..." }`. |

Validações principais: nome entre 2 e 120 caracteres; username de 3 a 30 caracteres, limitado a letras minúsculas, números, ponto e sublinhado; senha entre 8 e 72 caracteres; e-mail válido. O backend normaliza e-mail e username para minúsculas. Login de conta não verificada retorna erro `EMAIL_NAO_VERIFICADO`.

## Conta e configuração do ciclo

| Método e rota | Request/query | Resposta |
|---|---|---|
| `GET /usuarios/me` | — | Conta atual: `{ id, nome, username, email, temSenha, temGoogle, cicloConfigurado }`. |
| `PUT /usuarios/me` | `{ "nome", "username" }` | Conta atualizada. |
| `GET /usuarios/me/ciclo-config` | — | `{ "vigente": ConfigItem, "pendente": ConfigItem }`; `pendente` pode ser `null`. |
| `PUT /usuarios/me/ciclo-config` | `{ "tipo", "contagem", "dataInicial" }` | Nova configuração vigente/agendada. |
| `GET /usuarios/me/ciclo-config/previa?tipo=...&contagem=...&dataInicial=...` | `dataInicial` opcional | `{ "vigenteAPartirDe", "ciclos": [{ "inicio", "fim" }] }`. |

Enums de configuração: `tipo`: `SEMANAL`, `QUINZENAL`, `MENSAL`; `contagem`: `CALENDARIO`, `A_PARTIR_DE_DATA`. Enums são enviados como strings exatamente com esses nomes. `dataInicial` é uma data ISO; é obrigatória quando `contagem` for `A_PARTIR_DE_DATA` e ignorada para `CALENDARIO`.

## Cadastros

Listagens usam paginação zero-based e retornam `{ conteudo, pagina, tamanho, totalElementos, totalPaginas }`. Parâmetros comuns: `page` (padrão `0`), `size` (padrão `20`, máximo `50`), `busca` (padrão vazio) e `ativo` (opcional).

| Método e rota | Request/query | Resposta |
|---|---|---|
| `GET /servicos` | `ativo`, `busca`, `page`, `size` | Página de `{ id, nome, valorSugerido, ativo }`. |
| `POST /servicos` | `{ "nome", "valorSugerido" }` | `201` com o serviço criado. `valorSugerido` pode ser nulo. |
| `PUT /servicos/{id}` | Mesmo corpo do POST | Serviço atualizado. |
| `PATCH /servicos/{id}/ativo` | `{ "ativo": true }` | Serviço atualizado. |
| `GET /clientes` | `ativo`, `busca`, `page`, `size` | Página de `{ id, nome, nomeNormalizado, telefone, observacao, ativo }`. |
| `POST /clientes` | `{ "nome", "telefone", "observacao" }` | `201` com o cliente criado. |
| `PUT /clientes/{id}` | Mesmo corpo do POST | Cliente atualizado. |
| `PATCH /clientes/{id}/ativo` | `{ "ativo": true }` | Cliente atualizado. |
| `GET /clientes/{id}` | — | `{ "cliente": ClienteItem, "resumo": { "totalAtendimentos", "comissaoGerada", "primeiraVisita", "ultimaVisita" } }`. |
| `GET /clientes/{id}/lancamentos` | `page`, `size` (padrão 20, máximo 100) | Página de lançamentos com `resumo` agregado. |
| `GET /tipos-desconto` | `ativo`, `busca`, `page`, `size` | Página de `{ id, nome, ativo }`. |
| `POST /tipos-desconto` | `{ "nome" }` | `201` com o tipo criado. |
| `PUT /tipos-desconto/{id}` | `{ "nome" }` | Tipo atualizado. |
| `PATCH /tipos-desconto/{id}/ativo` | `{ "ativo": true }` | Tipo atualizado. |

`nome` é obrigatório. Serviço: até 100 caracteres; valor sugerido mínimo `0.01`. Cliente: nome até 120 caracteres, telefone até 20 caracteres (`0-9`, `+`, parênteses, espaço e hífen), observação até 500 caracteres. Tipo de desconto: nome até 60 caracteres. Cadastros inativos não podem ser usados em novos lançamentos.

## Ciclos

| Método e rota | Request/query | Resposta |
|---|---|---|
| `GET /ciclos` | `status` opcional (`ABERTO`/`FECHADO`), `page` padrão 0, `size` padrão 20, máximo 50 | Página de resumos de ciclo. |
| `GET /ciclos/atual` | — | Resumo do ciclo atual. |
| `GET /ciclos/{id}` | — | Resumo, incluindo descontos associados. |
| `POST /ciclos/{id}/fechar` | Body opcional: `{ "descontos": [DescontoRequest] }` | Resumo do ciclo fechado e totais recalculados. |
| `POST /ciclos/{id}/reabrir` | Sem body | Resumo do ciclo reaberto. |

Resumo: `{ id, inicio, fim, status, fechadoEm, quantidade, totalBruto, totalComissao, totalDescontosLancamentos, totalDescontosCiclo, totalLiquido, versao, descontos }`. Desconto de ciclo: `{ tipoDescontoId, modo, valor, descricao }`, onde `modo` é `VALOR` ou `PERCENTUAL`, `valor` é maior que zero e `descricao` tem até 200 caracteres. `descontos` retornados contém `{ id, tipoDescontoId, tipoDescontoNome, modo, valorInformado, valorCalculado, descricao }`. Em ciclo aberto, `totalDescontosCiclo` é `"0.00"`. Ciclo fechado rejeita alterações de lançamentos; conflito de estado retorna erro de domínio.

## Lançamentos

| Método e rota | Request/query | Resposta |
|---|---|---|
| `POST /lancamentos` | `{ servicoId, clienteId, data, valorBruto, percentual, observacao, descontos }` | `201` com o lançamento criado. |
| `PUT /lancamentos/{id}` | Mesmo corpo, acrescido de `versao` | Lançamento atualizado; `versao` previne sobrescrita concorrente. |
| `DELETE /lancamentos/{id}` | — | `204`; exclusão lógica. |
| `GET /lancamentos/{id}` | — | Detalhe do lançamento. |
| `GET /lancamentos` | `de`, `ate`, `cicloId`, `servicoId`, `clienteId`, `page`, `size` | Página filtrada com resumo agregado. |

Listagem de lançamentos: `page` padrão 0 e `size` padrão 20, máximo 100. Datas de filtro são inclusivas. Corpo de criação/edição: `servicoId` e `clienteId` UUIDs, `data` ISO, `valorBruto` maior que zero, `percentual` entre 0 e 100, `observacao` opcional (até 500 caracteres), `descontos` opcional. Cada desconto usa `{ tipoDescontoId, modo, valor, descricao }`; `modo` é `VALOR` ou `PERCENTUAL`, `valor` maior que zero, descrição até 200 caracteres.

Resposta de lançamento: `{ id, data, servico: { id, nome }, cliente: { id, nome }, valorBruto, percentual, comissao, descontos, totalDescontos, liquido, ciclo: { id, inicio, fim }, versao }`. Cada desconto retornado tem `{ id, tipo: { id, nome }, modo, valorInformado, valorCalculado, descricao }`. Resumo da página: `{ quantidade, bruto, comissao, descontos, liquido }`. A data futura, ciclo não configurado, cadastros inativos, descontos acima da comissão e versão desatualizada são rejeitados com códigos de erro próprios.

## Dashboard

`GET /dashboard?ciclos=6` — `ciclos` aceita 1 a 24, padrão 6.

Resposta:

```json
{
  "cicloAtual": {
    "id": "uuid",
    "inicio": "2025-03-01",
    "fim": "2025-03-31",
    "status": "ABERTO",
    "totalBruto": "1000.00",
    "comissao": "400.00",
    "descontos": "10.00",
    "liquido": "390.00",
    "quantidade": 10,
    "ticketMedio": "100.00",
    "servicoMaisRentavel": { "id": "uuid", "nome": "Serviço", "comissao": "200.00" }
  },
  "cicloAnterior": null,
  "variacao": { "comissaoPercentual": "5.00", "liquidoPercentual": "-2.50" },
  "evolucao": [{ "inicio": "2025-02-01", "fim": "2025-02-28", "status": "FECHADO", "comissao": "380.00", "liquido": "370.00" }],
  "acumulado": {
    "totalComissoes": "1500.00",
    "totalLancamentos": 40,
    "clientesAtivos": 12,
    "clienteTop": { "id": "uuid", "nome": "Cliente", "comissao": "500.00" },
    "ciclosFechados": 3
  }
}
```

Campos de ciclo e os identificadores de maior comissão podem ser nulos quando não houver dados suficientes. `evolucao` contém no máximo a quantidade solicitada de ciclos.

## Relatórios

### Construtor e listagem de clientes

`GET /relatorios` aceita:

| Parâmetro | Descrição |
|---|---|
| `de`, `ate` | Datas ISO inclusivas; `de` não pode ser posterior a `ate`. |
| `cicloId` | Um ou mais UUIDs; repita o parâmetro para múltiplos ciclos. |
| `servicoId`, `clienteId` | UUIDs para filtrar. |
| `agrupamento` | `SERVICO`, `CLIENTE`, `DIA`, `SEMANA`, `MES`, `CICLO`, `TIPO_DESCONTO`; pode ser omitido. |
| `metrica` | Um ou mais valores: `COMISSAO`, `VALOR_BRUTO`, `DESCONTOS`, `LIQUIDO`, `QUANTIDADE`, `TICKET_MEDIO`. Obrigatório; repita para múltiplas métricas. |
| `ordenarPor` | `rotulo` ou código de uma métrica solicitada (por exemplo, `comissao`). |
| `direcao` | `asc` ou `desc`; padrão `desc`. |
| `limite` | Linhas agrupadas, padrão 500, máximo 5000. |

`TIPO_DESCONTO` só pode ser usado com a métrica `DESCONTOS`. Resposta: `{ codigo, titulo, filtros, colunas, linhas, totais, truncado, geradoEm }`. Cada coluna tem `{ codigo, rotulo, tipo }`, com tipo `TEXTO`, `MOEDA`, `INTEIRO`, `DATA` ou `PERCENTUAL`. `linhas` e `totais` são dinâmicos segundo as métricas e agrupamento; use `colunas` para identificar e renderizar os valores.

`GET /relatorios/predefinidos/{codigo}` aceita `de`, `ate`, `agrupamento`, `ordem` e `dias` (padrão 30). Códigos atualmente aceitos:

`servicos-comissao`, `servicos-quantidade`, `servicos-rentaveis`, `clientes-top-comissao`, `clientes-top-quantidade`, `clientes-mais-atendidos`, `clientes-menos-atendidos`, `evolucao`, `descontos-por-tipo`, `descontos-por-periodo`, `ciclos-fechados`, `clientes-ultimos-atendimentos`, `clientes-sem-retorno`, `clientes-novos`.

- `evolucao`: agrupamento `DIA`, `SEMANA`, `MES` ou `CICLO` (padrão `MES`).
- `descontos-por-periodo`: agrupamento `DIA`, `SEMANA`, `MES` ou `CICLO` (padrão `MES`).
- `clientes-sem-retorno`: usa `dias` (mínimo 1) e considera clientes ativos.
- `servicos-rentaveis`: `ordem=menos` ordena do menor para o maior; demais valores ordenam do maior para o menor.

`GET /relatorios/clientes` lista clientes com `busca` (padrão vazio), `ordenarPor` (`nome`, `atendimentos`, `comissao`, `ultimaVisita`; padrão `nome`), `direcao` (`asc`/`desc`; padrão `asc`), `page` (padrão 0) e `size` (padrão 20, máximo 100). Resposta: `{ conteudo: [{ id, nome, atendimentos, comissao, ultimaVisita, ativo }], page, size, totalElementos, totalPaginas }`. Diferentemente das listagens de cadastro, a resposta usa os nomes `page` e `size`.

### Exportação CSV/PDF

- `GET /relatorios/exportar?formato=csv|pdf` exporta o construtor; aceita os mesmos filtros, métricas e ordenação, mas sem parâmetro `limite`.
- `GET /relatorios/predefinidos/{codigo}/exportar?formato=csv|pdf` exporta relatório predefinido; aceita `de`, `ate`, `agrupamento`, `ordem` e `dias`.
- `GET /relatorios/clientes/exportar?formato=csv|pdf` exporta a listagem de clientes; aceita `busca`, `ordenarPor` e `direcao`.

Respostas bem-sucedidas são arquivos para download, com `Content-Disposition` e nomes iniciados por `relatorio-`. CSV usa separador `;`, BOM UTF-8, datas em `dd/MM/yyyy`, vírgula como separador decimal e proteção contra conteúdo que possa ser interpretado como fórmula de planilha. PDF usa `application/pdf`, valores de moeda formatados em reais e página A4 (paisagem quando há mais de seis colunas). O backend rejeita exportações truncadas ou acima de 20.000 linhas com `RELATORIO_MUITO_GRANDE` (422). Para tratar erros de exportação, confira o status e o `Content-Type` antes de iniciar o download.

## Erros e respostas HTTP

Erros usam `application/problem+json`, com status HTTP e campos como:

```json
{
  "type": "about:blank",
  "title": "Dados inválidos",
  "status": 400,
  "detail": "Um ou mais campos são inválidos.",
  "code": "VALIDACAO",
  "fields": [{ "campo": "email", "mensagem": "deve ser um endereço de e-mail bem formado" }]
}
```

`fields` aparece para erros de validação; cada item contém `campo` e `mensagem`. `detail` é texto para exibição contextual, não uma chave estável. Use `code` para comportamento da interface. Códigos principais:

| Código | HTTP | Uso |
|---|---:|---|
| `VALIDACAO` | 400 | Corpo ou parâmetro inválido. |
| `NAO_AUTENTICADO`, `CREDENCIAIS_INVALIDAS`, `SESSAO_INVALIDA`, `TOKEN_GOOGLE_INVALIDO` | 401 | Falha de autenticação ou sessão. |
| `ACESSO_NEGADO`, `EMAIL_NAO_VERIFICADO` | 403 | Acesso não permitido ou e-mail pendente de verificação. |
| `RECURSO_NAO_ENCONTRADO` | 404 | Recurso inexistente. |
| `USERNAME_EM_USO`, `EMAIL_EM_USO`, `CLIENTE_DUPLICADO`, `CICLO_FECHADO`, `CICLO_JA_FECHADO`, `CICLO_NAO_FECHADO`, `CONFLITO_VERSAO` | 409 | Conflito de estado ou unicidade. |
| `LIMITE_EXCEDIDO` | 429 | Rate limit; pode incluir `Retry-After` em segundos. |
| `CICLO_NAO_CONFIGURADO`, `SERVICO_INATIVO`, `CLIENTE_INATIVO`, `TIPO_DESCONTO_INATIVO`, `DATA_FUTURA`, `DESCONTO_EXCEDE_BASE`, `RELATORIO_MUITO_GRANDE` | 422 | Regra de negócio ou limite excedido. |
| `RELATORIO_INVALIDO` | 400 | Parâmetros incompatíveis ou código/formato não suportado. |
| `ERRO_INTERNO` | 500 | Erro inesperado; não exibir detalhes internos. |

## Limites e pontos de integração

- Máximo de página: `100` em lançamentos e relatórios de clientes; `50` em ciclos e cadastros. Os máximos são validados no servidor.
- O refresh depende de cookie same-site e origem CORS permitida; em desenvolvimento cross-origin, configurar o frontend com credenciais e alinhar domínios/HTTPS conforme `SameSite=Strict` e a flag `Secure`.
- Respostas de relatório têm schema dinâmico; o frontend deve renderizar a tabela com base em `colunas` e interpretar valores segundo `tipo`, sem fixar a ordem das propriedades de `linhas`.
- Os endpoints de exportação retornam binário, não o objeto JSON de relatório. O frontend deve enviar os mesmos filtros desejados ao endpoint de exportação.
- A documentação representa as rotas implementadas nas fases B0–B10. Não descreve implantação, domínio público, URL final, configuração de produção ou trabalho da fase B11, ainda adiada.
