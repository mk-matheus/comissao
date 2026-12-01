package com.mkmateus.api.relatorio;

import java.time.Instant;
import java.util.List;
import java.util.Map;

public final class RelatorioDtos {
    private RelatorioDtos() {
    }

    public enum TipoColuna { TEXTO, MOEDA, INTEIRO, DATA, PERCENTUAL }

    public record Coluna(String codigo, String rotulo, TipoColuna tipo) {
    }

    public record Resultado(String codigo, String titulo, Map<String, Object> filtros,
                            List<Coluna> colunas, List<Map<String, Object>> linhas,
                            Map<String, Object> totais, boolean truncado, Instant geradoEm) {
    }

    public record ClienteItem(String id, String nome, long atendimentos, String comissao,
                              java.time.LocalDate ultimaVisita, boolean ativo) {
    }

    public record ClientePagina(List<ClienteItem> conteudo, int pagina, int tamanho,
                                long totalElementos, int totalPaginas) {
    }
}
