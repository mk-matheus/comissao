package com.mkmateus.api.relatorio;

import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import com.mkmateus.api.common.tempo.TempoService;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RelatorioService {
    private final UsuarioAtual atual;
    private final TempoService tempo;
    private final NamedParameterJdbcTemplate jdbc;

    public RelatorioService(UsuarioAtual atual, TempoService tempo,
                            NamedParameterJdbcTemplate jdbc) {
        this.atual = atual;
        this.tempo = tempo;
        this.jdbc = jdbc;
    }

    @Transactional
    public RelatorioDtos.Resultado construir(LocalDate de, LocalDate ate, List<UUID> ciclos,
                                             UUID servicoId, UUID clienteId,
                                             String agrupamentoTexto, List<String> metricasTexto,
                                             String ordenarPor, String direcao, int limite) {
        return construirInterno(de, ate, ciclos, servicoId, clienteId, agrupamentoTexto,
                metricasTexto, ordenarPor, direcao, limite, false);
    }

    @Transactional
    public RelatorioDtos.Resultado construirExportacao(LocalDate de, LocalDate ate, List<UUID> ciclos,
                                                       UUID servicoId, UUID clienteId,
                                                       String agrupamentoTexto, List<String> metricasTexto,
                                                       String ordenarPor, String direcao) {
        return construirInterno(de, ate, ciclos, servicoId, clienteId, agrupamentoTexto,
                metricasTexto, ordenarPor, direcao, 20000, true);
    }

    private RelatorioDtos.Resultado construirInterno(LocalDate de, LocalDate ate, List<UUID> ciclos,
                                                      UUID servicoId, UUID clienteId,
                                                      String agrupamentoTexto, List<String> metricasTexto,
                                                      String ordenarPor, String direcao, int limite,
                                                      boolean exportacao) {
        UUID usuarioId = atual.id();
        setTimeout();
        if (de != null && ate != null && de.isAfter(ate)) {
            throw relatorioInvalido();
        }
        if (limite < 1 || limite > (exportacao ? 20000 : 5000)) {
            throw relatorioInvalido();
        }
        if (direcao == null || !(direcao.equalsIgnoreCase("asc") || direcao.equalsIgnoreCase("desc"))) {
            throw relatorioInvalido();
        }
        if (metricasTexto == null || metricasTexto.isEmpty()) {
            throw relatorioInvalido();
        }

        List<Metrica> metricas = new ArrayList<>();
        for (String texto : metricasTexto) {
            try {
                metricas.add(Metrica.valueOf(texto.toUpperCase()));
            } catch (RuntimeException ex) {
                throw relatorioInvalido();
            }
        }
        Agrupamento agrupamento = null;
        if (agrupamentoTexto != null && !agrupamentoTexto.isBlank()) {
            try {
                agrupamento = Agrupamento.valueOf(agrupamentoTexto.toUpperCase());
            } catch (RuntimeException ex) {
                throw relatorioInvalido();
            }
        }
        if (agrupamento == Agrupamento.TIPO_DESCONTO
                && !(metricas.size() == 1 && metricas.get(0) == Metrica.DESCONTOS)) {
            throw relatorioInvalido();
        }

        Map<String, Object> filtros = new LinkedHashMap<>();
        filtros.put("de", de);
        filtros.put("ate", ate);
        filtros.put("ciclos", ciclos);
        filtros.put("servicoId", servicoId);
        filtros.put("clienteId", clienteId);

        if (ordenarPor != null && !ordenarPor.isBlank()) {
            String ordenarPorInformado = ordenarPor;
            boolean colunaValida = ordenarPorInformado.equals("rotulo")
                    || metricas.stream().anyMatch(m -> codigo(m).equals(ordenarPorInformado));
            if (!colunaValida) {
                throw relatorioInvalido();
            }
        }
        if (ordenarPor == null || ordenarPor.isBlank()) {
            ordenarPor = codigo(metricas.get(0));
        }

        RelatorioResultado bruto;
        if (agrupamento == Agrupamento.TIPO_DESCONTO) {
            bruto = consultaTipoDesconto(usuarioId, de, ate, ciclos, servicoId, clienteId,
                    metricas, ordenarPor, direcao, limite);
        } else {
            bruto = consultaLancamentos(usuarioId, de, ate, ciclos, servicoId, clienteId,
                    agrupamento, metricas, ordenarPor, direcao, limite);
        }
        return new RelatorioDtos.Resultado("construtor", "Relatório personalizado", filtros,
                bruto.colunas(), bruto.linhas(), bruto.totais(), bruto.truncado(), Instant.now());
    }

    private record RelatorioResultado(List<RelatorioDtos.Coluna> colunas,
                                      List<Map<String, Object>> linhas,
                                      Map<String, Object> totais,
                                      boolean truncado) {
    }

    private RelatorioResultado consultaLancamentos(UUID usuarioId, LocalDate de, LocalDate ate,
                                                   List<UUID> ciclos, UUID servicoId, UUID clienteId,
                                                   Agrupamento agrupamento, List<Metrica> metricas,
                                                   String ordenarPor, String direcao, int limite) {
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("uid", usuarioId);
        StringBuilder filtros = new StringBuilder();
        if (de != null) {
            filtros.append(" and l.data >= :de");
            params.addValue("de", de);
        }
        if (ate != null) {
            filtros.append(" and l.data <= :ate");
            params.addValue("ate", ate);
        }
        if (servicoId != null) {
            filtros.append(" and l.servico_id = :servicoId");
            params.addValue("servicoId", servicoId);
        }
        if (clienteId != null) {
            filtros.append(" and l.cliente_id = :clienteId");
            params.addValue("clienteId", clienteId);
        }
        if (ciclos != null && !ciclos.isEmpty()) {
            filtros.append(" and l.ciclo_id in (:cicloIds)");
            params.addValue("cicloIds", ciclos);
        }

        String where = filtros.toString();
        String cte = """
                WITH base AS (
                  select l.id, l.usuario_id, l.ciclo_id, l.servico_id, l.servico_nome,
                         l.cliente_id, cl.nome as cliente_nome, l.data, l.valor_bruto,
                         l.percentual, l.valor_comissao,
                         coalesce((select sum(d.valor_calculado) from desconto d
                                   where d.lancamento_id = l.id), 0) as desconto_lancamento,
                         coalesce((select sum(dc.valor_calculado) from desconto dc
                                   join ciclo cc on cc.id = dc.ciclo_id and cc.usuario_id = dc.usuario_id
                                   where dc.ciclo_id = l.ciclo_id and cc.status = 'FECHADO'), 0) as desconto_ciclo
                  from lancamento l
                  join cliente cl on cl.id = l.cliente_id and cl.usuario_id = l.usuario_id
                  where l.usuario_id = :uid and l.excluido_em is null
                """ + where + ")";

        List<RelatorioDtos.Coluna> colunas = new ArrayList<>();
        if (agrupamento != null) {
            colunas.add(rotuloColuna(agrupamento));
        }
        for (Metrica metrica : metricas) {
            colunas.add(new RelatorioDtos.Coluna(codigo(metrica), rotulo(metrica), tipo(metrica)));
        }

        if (agrupamento == null) {
            String selectMetricas = metricas.stream()
                    .map(m -> expressaoTotal(m, agrupamento) + " as " + codigo(m))
                    .reduce((a, b) -> a + ", " + b).orElse("1 as quantidade");
            String sql = cte + " select " + selectMetricas + " from base";
            Map<String, Object> row = primeiro(jdbc.queryForList(sql, params));
            List<Map<String, Object>> linhas = row.isEmpty() ? List.of() : List.of(row);
            Map<String, Object> totais = new LinkedHashMap<>(row);
            return new RelatorioResultado(colunas, linhas, totais, false);
        }

        String agrupamentoSql = agrupamentoExpressao(agrupamento);
        String select = agrupamentoSql + " as chave, " + agrupamentoRotulo(agrupamento)
                + " as rotulo, "
                + metricas.stream()
                .map(m -> expressaoMetrica(m, agrupamento) + " as " + codigo(m))
                .reduce((a, b) -> a + ", " + b).orElseThrow();
        String orderBy;
        if (ordenarPor.equals("rotulo")) {
            orderBy = "rotulo";
        } else {
            String codigo = codigoSeguro(ordenarPor, metricas);
            orderBy = codigo;
        }
        String direction = direcao.equalsIgnoreCase("asc") ? "ASC" : "DESC";
        String sql = cte + " select " + select + " from base group by "
                + agrupamentoSql + ", " + agrupamentoRotulo(agrupamento)
                + " order by " + orderBy + " " + direction + " limit " + (limite + 1);

        List<Map<String, Object>> rows = jdbc.queryForList(sql, params);
        boolean truncado = rows.size() > limite;
        if (truncado) {
            rows = rows.subList(0, limite);
        }
        List<Map<String, Object>> linhas = rows.stream().map(this::normalizarLinha).toList();

        MapSqlParameterSource totParams = new MapSqlParameterSource(params.getValues());
        String totaisSql = cte + " select "
                + metricas.stream()
                .map(m -> expressaoTotal(m, agrupamento) + " as " + codigo(m))
                .reduce((a, b) -> a + ", " + b).orElseThrow()
                + " from base";
        Map<String, Object> totais = primeiro(jdbc.queryForList(totaisSql, totParams));
        return new RelatorioResultado(colunas, linhas, normalizarTotais(totais), truncado);
    }

    private RelatorioResultado consultaTipoDesconto(UUID usuarioId, LocalDate de, LocalDate ate,
                                                    List<UUID> ciclos, UUID servicoId, UUID clienteId,
                                                    List<Metrica> metricas, String ordenarPor,
                                                    String direcao, int limite) {
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("uid", usuarioId);
        StringBuilder filtrosLancamento = new StringBuilder();
        StringBuilder filtrosCiclo = new StringBuilder();
        if (de != null) {
            filtrosLancamento.append(" and l.data >= :de");
            filtrosCiclo.append(" and c.data_inicio >= :de");
            params.addValue("de", de);
        }
        if (ate != null) {
            filtrosLancamento.append(" and l.data <= :ate");
            filtrosCiclo.append(" and c.data_inicio <= :ate");
            params.addValue("ate", ate);
        }
        if (servicoId != null) {
            filtrosLancamento.append(" and l.servico_id = :servicoId");
            params.addValue("servicoId", servicoId);
        }
        if (clienteId != null) {
            filtrosLancamento.append(" and l.cliente_id = :clienteId");
            params.addValue("clienteId", clienteId);
        }
        if (ciclos != null && !ciclos.isEmpty()) {
            filtrosLancamento.append(" and l.ciclo_id in (:cicloIds)");
            filtrosCiclo.append(" and c.id in (:cicloIds)");
            params.addValue("cicloIds", ciclos);
        }
        String sql = """
                WITH dados AS (
                  select td.id as tipo_id, td.nome as rotulo, d.valor_calculado
                  from desconto d
                  join tipo_desconto td on td.id = d.tipo_desconto_id and td.usuario_id = d.usuario_id
                  join lancamento l on l.id = d.lancamento_id and l.usuario_id = d.usuario_id
                  where d.usuario_id = :uid and l.excluido_em is null
                """ + filtrosLancamento + """
                  union all
                  select td.id as tipo_id, td.nome as rotulo, d.valor_calculado
                  from desconto d
                  join tipo_desconto td on td.id = d.tipo_desconto_id and td.usuario_id = d.usuario_id
                  join ciclo c on c.id = d.ciclo_id and c.usuario_id = d.usuario_id
                  where d.usuario_id = :uid and c.status = 'FECHADO'
                """ + filtrosCiclo + """
                )
                select tipo_id as chave, rotulo,
                       sum(valor_calculado) as descontos
                from dados
                group by tipo_id, rotulo
                order by """ + (ordenarPor.equals("rotulo") ? "rotulo" : "descontos")
                + " " + (direcao.equalsIgnoreCase("asc") ? "ASC" : "DESC")
                + " limit " + (limite + 1);

        List<Map<String, Object>> rows = jdbc.queryForList(sql, params);
        boolean truncado = rows.size() > limite;
        if (truncado) {
            rows = rows.subList(0, limite);
        }
        List<RelatorioDtos.Coluna> colunas = List.of(
                new RelatorioDtos.Coluna("rotulo", "Tipo de desconto", RelatorioDtos.TipoColuna.TEXTO),
                new RelatorioDtos.Coluna("descontos", "Descontos", RelatorioDtos.TipoColuna.MOEDA));
        List<Map<String, Object>> linhas = rows.stream().map(this::normalizarLinha).toList();
        BigDecimal total = rows.stream()
                .map(r -> decimal(r.get("descontos")))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        Map<String, Object> totais = Map.of("descontos", dinheiro(total));
        return new RelatorioResultado(colunas, linhas, totais, truncado);
    }

    private String agrupamentoExpressao(Agrupamento agrupamento) {
        return switch (agrupamento) {
            case SERVICO -> "base.servico_id";
            case CLIENTE -> "base.cliente_id";
            case DIA -> "base.data";
            case SEMANA -> "date_trunc('week', base.data)::date";
            case MES -> "date_trunc('month', base.data)::date";
            case CICLO -> "base.ciclo_id";
            case TIPO_DESCONTO -> "base.ciclo_id";
        };
    }

    private String agrupamentoRotulo(Agrupamento agrupamento) {
        return switch (agrupamento) {
            case SERVICO -> "base.servico_nome";
            case CLIENTE -> "base.cliente_nome";
            case DIA, SEMANA, MES -> "cast(" + agrupamentoExpressao(agrupamento) + " as text)";
            case CICLO -> "cast(base.ciclo_id as text)";
            case TIPO_DESCONTO -> "cast(base.ciclo_id as text)";
        };
    }

    private String expressaoMetrica(Metrica metrica, Agrupamento agrupamento) {
        return switch (metrica) {
            case COMISSAO -> "coalesce(sum(base.valor_comissao), 0)";
            case VALOR_BRUTO -> "coalesce(sum(base.valor_bruto), 0)";
            case DESCONTOS -> agrupamento == Agrupamento.CICLO
                    ? "coalesce(sum(base.desconto_lancamento + base.desconto_ciclo), 0)"
                    : "coalesce(sum(base.desconto_lancamento), 0)";
            case LIQUIDO -> agrupamento == Agrupamento.CICLO
                    ? "coalesce(sum(base.valor_comissao - base.desconto_lancamento - base.desconto_ciclo), 0)"
                    : "coalesce(sum(base.valor_comissao - base.desconto_lancamento), 0)";
            case QUANTIDADE -> "count(base.id)";
            case TICKET_MEDIO -> "case when count(base.id)=0 then 0 "
                    + "else coalesce(sum(base.valor_bruto),0)/count(base.id) end";
        };
    }

    private String expressaoTotal(Metrica metrica, Agrupamento agrupamento) {
        return switch (metrica) {
            case COMISSAO -> "coalesce(sum(base.valor_comissao), 0)";
            case VALOR_BRUTO -> "coalesce(sum(base.valor_bruto), 0)";
            case DESCONTOS -> "coalesce(sum(base.desconto_lancamento"
                    + (agrupamento == Agrupamento.CICLO ? " + base.desconto_ciclo" : "") + "), 0)";
            case LIQUIDO -> "coalesce(sum(base.valor_comissao - base.desconto_lancamento"
                    + (agrupamento == Agrupamento.CICLO ? " - base.desconto_ciclo" : "") + "), 0)";
            case QUANTIDADE -> "count(base.id)";
            case TICKET_MEDIO -> "case when count(base.id)=0 then 0 "
                    + "else coalesce(sum(base.valor_bruto),0)/count(base.id) end";
        };
    }

    private RelatorioDtos.Coluna rotuloColuna(Agrupamento agrupamento) {
        String rotulo = switch (agrupamento) {
            case SERVICO -> "Serviço";
            case CLIENTE -> "Cliente";
            case DIA -> "Dia";
            case SEMANA -> "Semana";
            case MES -> "Mês";
            case CICLO -> "Ciclo";
            case TIPO_DESCONTO -> "Tipo de desconto";
        };
        RelatorioDtos.TipoColuna tipo = switch (agrupamento) {
            case DIA, SEMANA, MES -> RelatorioDtos.TipoColuna.DATA;
            default -> RelatorioDtos.TipoColuna.TEXTO;
        };
        return new RelatorioDtos.Coluna("rotulo", rotulo, tipo);
    }

    private String codigo(Metrica metrica) {
        return metrica.name().toLowerCase();
    }

    private String codigoSeguro(String ordenarPor, List<Metrica> metricas) {
        for (Metrica metrica : metricas) {
            if (codigo(metrica).equals(ordenarPor)) {
                return codigo(metrica);
            }
        }
        throw relatorioInvalido();
    }

    private String rotulo(Metrica metrica) {
        return switch (metrica) {
            case COMISSAO -> "Comissão";
            case VALOR_BRUTO -> "Valor bruto";
            case DESCONTOS -> "Descontos";
            case LIQUIDO -> "Líquido";
            case QUANTIDADE -> "Quantidade";
            case TICKET_MEDIO -> "Ticket médio";
        };
    }

    private RelatorioDtos.TipoColuna tipo(Metrica metrica) {
        return metrica == Metrica.QUANTIDADE ? RelatorioDtos.TipoColuna.INTEIRO
                : metrica == Metrica.TICKET_MEDIO || metrica == Metrica.COMISSAO
                || metrica == Metrica.VALOR_BRUTO || metrica == Metrica.DESCONTOS
                || metrica == Metrica.LIQUIDO ? RelatorioDtos.TipoColuna.MOEDA
                : RelatorioDtos.TipoColuna.MOEDA;
    }

    private Map<String, Object> normalizarLinha(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((key, value) -> {
            if (value instanceof Number n) {
                result.put(key, n instanceof Integer || n instanceof Long
                        ? n : dinheiro(decimal(value)));
            } else if (value instanceof Timestamp ts) {
                result.put(key, ts.toLocalDateTime().toLocalDate());
            } else if (value instanceof java.sql.Date date) {
                result.put(key, date.toLocalDate());
            } else {
                result.put(key, value);
            }
        });
        return result;
    }

    private Map<String, Object> normalizarTotais(Map<String, Object> row) {
        Map<String, Object> result = new LinkedHashMap<>();
        row.forEach((key, value) -> result.put(key,
                value instanceof Number n && !(n instanceof Integer) && !(n instanceof Long)
                        ? dinheiro(decimal(value)) : value));
        return result;
    }

    private Map<String, Object> primeiro(List<Map<String, Object>> rows) {
        return rows.isEmpty() ? Map.of() : rows.get(0);
    }

    @Transactional
    public RelatorioDtos.Resultado predefinido(String codigo, LocalDate de, LocalDate ate,
                                               String agrupamento, String ordem, int dias) {
        setTimeout();
        if (codigo == null) {
            throw relatorioInvalido();
        }
        return switch (codigo) {
            case "servicos-comissao" -> construir(de, ate, null, null, null, "SERVICO",
                    List.of("COMISSAO"), "comissao", "desc", 500);
            case "servicos-quantidade" -> construir(de, ate, null, null, null, "SERVICO",
                    List.of("QUANTIDADE"), "quantidade", "desc", 500);
            case "servicos-rentaveis" -> construir(de, ate, null, null, null, "SERVICO",
                    List.of("COMISSAO"), "comissao",
                    "menos".equalsIgnoreCase(ordem) ? "asc" : "desc", 500);
            case "clientes-top-comissao" -> construir(de, ate, null, null, null, "CLIENTE",
                    List.of("COMISSAO"), "comissao", "desc", 500);
            case "clientes-top-quantidade", "clientes-mais-atendidos" ->
                    construir(de, ate, null, null, null, "CLIENTE",
                            List.of("QUANTIDADE"), "quantidade", "desc", 500);
            case "clientes-menos-atendidos" -> construir(de, ate, null, null, null, "CLIENTE",
                    List.of("QUANTIDADE"), "quantidade", "asc", 500);
            case "evolucao" -> construir(de, ate, null, null, null,
                    normalizarAgrupamentoEvolucao(agrupamento),
                    List.of("COMISSAO", "LIQUIDO"), "rotulo", "asc", 500);
            case "descontos-por-tipo" -> construir(de, ate, null, null, null, "TIPO_DESCONTO",
                    List.of("DESCONTOS"), "descontos", "desc", 500);
            case "descontos-por-periodo" -> construir(de, ate, null, null, null,
                    agrupamento == null ? "MES" : agrupamento.toUpperCase(),
                    List.of("DESCONTOS"), "rotulo", "asc", 500);
            case "ciclos-fechados" -> ciclosFechados(de, ate);
            case "clientes-ultimos-atendimentos" -> ultimosAtendimentos(de, ate);
            case "clientes-sem-retorno" -> clientesSemRetorno(dias);
            case "clientes-novos" -> clientesNovos(de, ate);
            default -> throw relatorioInvalido();
        };
    }

    private String normalizarAgrupamentoEvolucao(String agrupamento) {
        if (agrupamento == null) {
            return "MES";
        }
        String valor = agrupamento.toUpperCase();
        if (!List.of("DIA", "SEMANA", "MES", "CICLO").contains(valor)) {
            throw relatorioInvalido();
        }
        return valor;
    }

    private RelatorioDtos.Resultado ciclosFechados(LocalDate de, LocalDate ate) {
        UUID usuarioId = atual.id();
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("uid", usuarioId);
        StringBuilder filtros = new StringBuilder();
        if (de != null) {
            filtros.append(" and c.data_inicio >= :de");
            params.addValue("de", de);
        }
        if (ate != null) {
            filtros.append(" and c.data_fim <= :ate");
            params.addValue("ate", ate);
        }
        String sql = """
                select c.id, c.data_inicio, c.data_fim, c.status,
                       c.total_bruto, c.total_comissao,
                       c.total_descontos_lancamentos + c.total_descontos_ciclo as descontos,
                       c.total_liquido
                from ciclo c
                where c.usuario_id = :uid and c.status = 'FECHADO'
                """ + filtros + " order by c.data_inicio desc";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params);
        List<RelatorioDtos.Coluna> colunas = List.of(
                new RelatorioDtos.Coluna("inicio", "Início", RelatorioDtos.TipoColuna.DATA),
                new RelatorioDtos.Coluna("fim", "Fim", RelatorioDtos.TipoColuna.DATA),
                new RelatorioDtos.Coluna("totalBruto", "Valor bruto", RelatorioDtos.TipoColuna.MOEDA),
                new RelatorioDtos.Coluna("totalComissao", "Comissão", RelatorioDtos.TipoColuna.MOEDA),
                new RelatorioDtos.Coluna("descontos", "Descontos", RelatorioDtos.TipoColuna.MOEDA),
                new RelatorioDtos.Coluna("totalLiquido", "Líquido", RelatorioDtos.TipoColuna.MOEDA));
        List<Map<String, Object>> linhas = rows.stream().map(this::normalizarLinha).toList();
        return new RelatorioDtos.Resultado("ciclos-fechados", "Ciclos fechados", Map.of(),
                colunas, linhas, Map.of(), false, Instant.now());
    }

    private RelatorioDtos.Resultado ultimosAtendimentos(LocalDate de, LocalDate ate) {
        UUID usuarioId = atual.id();
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("uid", usuarioId);
        StringBuilder filtros = new StringBuilder();
        if (de != null) {
            filtros.append(" and l.data >= :de");
            params.addValue("de", de);
        }
        if (ate != null) {
            filtros.append(" and l.data <= :ate");
            params.addValue("ate", ate);
        }
        String sql = """
                select distinct on (l.cliente_id)
                       c.id, c.nome as cliente, l.data as ultima_visita,
                       l.servico_nome as servico, l.valor_bruto
                from lancamento l
                join cliente c on c.id = l.cliente_id and c.usuario_id = l.usuario_id
                where l.usuario_id = :uid and l.excluido_em is null
                """ + filtros + " order by l.cliente_id, l.data desc";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params).stream()
                .map(this::normalizarLinha).toList();
        List<RelatorioDtos.Coluna> colunas = List.of(
                new RelatorioDtos.Coluna("cliente", "Cliente", RelatorioDtos.TipoColuna.TEXTO),
                new RelatorioDtos.Coluna("ultima_visita", "Última visita", RelatorioDtos.TipoColuna.DATA),
                new RelatorioDtos.Coluna("servico", "Serviço", RelatorioDtos.TipoColuna.TEXTO),
                new RelatorioDtos.Coluna("valor_bruto", "Valor", RelatorioDtos.TipoColuna.MOEDA));
        return new RelatorioDtos.Resultado("clientes-ultimos-atendimentos",
                "Últimos atendimentos", Map.of(), colunas, rows, Map.of(), false, Instant.now());
    }

    private RelatorioDtos.Resultado clientesSemRetorno(int dias) {
        if (dias < 1) {
            throw relatorioInvalido();
        }
        UUID usuarioId = atual.id();
        LocalDate limite = tempo.hoje().minusDays(dias);
        String sql = """
                select c.id, c.nome,
                       max(l.data) as ultima_visita
                from cliente c
                left join lancamento l on l.cliente_id = c.id
                    and l.usuario_id = c.usuario_id and l.excluido_em is null
                where c.usuario_id = :uid and c.ativo = true
                group by c.id, c.nome
                having max(l.data) is null or max(l.data) < :limite
                order by ultima_visita asc nulls first, c.nome asc
                """;
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("uid", usuarioId).addValue("limite", limite);
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params).stream()
                .map(this::normalizarLinha).toList();
        List<RelatorioDtos.Coluna> colunas = List.of(
                new RelatorioDtos.Coluna("nome", "Cliente", RelatorioDtos.TipoColuna.TEXTO),
                new RelatorioDtos.Coluna("ultima_visita", "Última visita", RelatorioDtos.TipoColuna.DATA));
        return new RelatorioDtos.Resultado("clientes-sem-retorno", "Clientes sem retorno",
                Map.of("dias", dias), colunas, rows, Map.of(), false, Instant.now());
    }

    private RelatorioDtos.Resultado clientesNovos(LocalDate de, LocalDate ate) {
        UUID usuarioId = atual.id();
        MapSqlParameterSource params = new MapSqlParameterSource().addValue("uid", usuarioId);
        if (de != null) {
            params.addValue("de", de);
        }
        if (ate != null) {
            params.addValue("ate", ate);
        }
        String sql = """
                select c.id, c.nome, min(l.data) as primeira_visita
                from cliente c
                join lancamento l on l.cliente_id = c.id
                    and l.usuario_id = c.usuario_id and l.excluido_em is null
                where c.usuario_id = :uid
                """ + (de != null ? " and l.data >= :de" : "")
                + (ate != null ? " and l.data <= :ate" : "")
                + """
                 group by c.id, c.nome
                 having min(l.data) = (
                   select min(l2.data) from lancamento l2
                   where l2.cliente_id = c.id and l2.usuario_id = c.usuario_id
                     and l2.excluido_em is null
                 )
                 order by primeira_visita desc, c.nome asc
                 """;
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params).stream()
                .map(this::normalizarLinha).toList();
        List<RelatorioDtos.Coluna> colunas = List.of(
                new RelatorioDtos.Coluna("nome", "Cliente", RelatorioDtos.TipoColuna.TEXTO),
                new RelatorioDtos.Coluna("primeira_visita", "Primeira visita", RelatorioDtos.TipoColuna.DATA));
        return new RelatorioDtos.Resultado("clientes-novos", "Clientes novos",
                Map.of(), colunas, rows, Map.of(), false, Instant.now());
    }

    @Transactional(readOnly = true)
    public RelatorioDtos.ClientePagina clientes(String busca, String ordenarPor,
                                                String direcao, int page, int size) {
        UUID usuarioId = atual.id();
        setTimeout();
        Map<String, String> colunas = Map.of(
                "nome", "nome",
                "atendimentos", "atendimentos",
                "comissao", "comissao",
                "ultimaVisita", "ultima_visita");
        if (!colunas.containsKey(ordenarPor)
                || direcao == null
                || !(direcao.equalsIgnoreCase("asc") || direcao.equalsIgnoreCase("desc"))) {
            throw relatorioInvalido();
        }
        if (page < 0 || size < 1 || size > 100) {
            throw relatorioInvalido();
        }
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("uid", usuarioId)
                .addValue("busca", "%" + (busca == null ? "" : busca.trim()).toLowerCase() + "%")
                .addValue("limit", size)
                .addValue("offset", page * size);
        String order = colunas.get(ordenarPor);
        String direction = direcao.equalsIgnoreCase("asc") ? "ASC" : "DESC";
        String sql = """
                WITH resumo AS (
                  select c.id, c.nome, c.ativo,
                         count(l.id) as atendimentos,
                         coalesce(sum(l.valor_comissao), 0) as comissao,
                         max(l.data) as ultima_visita
                  from cliente c
                  left join lancamento l on l.cliente_id = c.id
                    and l.usuario_id = c.usuario_id and l.excluido_em is null
                  where c.usuario_id = :uid
                    and lower(c.nome) like :busca
                  group by c.id, c.nome, c.ativo
                )
                select * from resumo
                """;
        sql += " order by " + order + " " + direction + ", nome ASC"
                + " limit :limit offset :offset";
        List<Map<String, Object>> rows = jdbc.queryForList(sql, params);
        String countSql = """
                select count(*) from cliente c
                where c.usuario_id = :uid
                  and lower(c.nome) like :busca
                """;
        long total = jdbc.queryForObject(countSql, params, Long.class);
        List<RelatorioDtos.ClienteItem> conteudo = rows.stream().map(row ->
                new RelatorioDtos.ClienteItem(
                        row.get("id").toString(),
                        (String) row.get("nome"),
                        ((Number) row.get("atendimentos")).longValue(),
                        dinheiro(decimal(row.get("comissao"))),
                        row.get("ultima_visita") == null ? null
                                : ((java.sql.Date) row.get("ultima_visita")).toLocalDate(),
                        (Boolean) row.get("ativo"))).toList();
        int totalPaginas = (int) ((total + size - 1) / size);
        return new RelatorioDtos.ClientePagina(conteudo, page, size, total, totalPaginas);
    }

    @Transactional(readOnly = true)
    public List<RelatorioDtos.ClienteItem> exportarClientes(String busca, String ordenarPor,
                                                            String direcao) {
        if (!List.of("nome", "atendimentos", "comissao", "ultimaVisita").contains(ordenarPor)
                || direcao == null
                || !(direcao.equalsIgnoreCase("asc") || direcao.equalsIgnoreCase("desc"))) {
            throw relatorioInvalido();
        }
        List<RelatorioDtos.ClienteItem> todas = new ArrayList<>();
        int page = 0;
        while (true) {
            RelatorioDtos.ClientePagina pagina = clientes(busca, ordenarPor, direcao, page, 100);
            todas.addAll(pagina.conteudo());
            if (todas.size() > 20000) {
                throw new ApiException(ErrorCode.RELATORIO_MUITO_GRANDE);
            }
            if (pagina.totalPaginas() <= page + 1) {
                break;
            }
            page++;
        }
        return todas;
    }

    private void setTimeout() {
        jdbc.getJdbcTemplate().execute("SET LOCAL statement_timeout = '5s'");
    }

    private ApiException relatorioInvalido() {
        return new ApiException(ErrorCode.RELATORIO_INVALIDO);
    }

    private static BigDecimal decimal(Object value) {
        if (value == null) {
            return BigDecimal.ZERO;
        }
        return value instanceof BigDecimal b ? b : new BigDecimal(value.toString());
    }

    private static String dinheiro(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
