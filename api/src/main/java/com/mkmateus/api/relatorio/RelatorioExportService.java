package com.mkmateus.api.relatorio;

import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.security.UsuarioAtual;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class RelatorioExportService {
    private static final Logger log = LoggerFactory.getLogger(RelatorioExportService.class);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("yyyyMMdd");

    private final UsuarioAtual atual;
    private final RelatorioService relatorios;
    private final CsvExportador csv;
    private final PdfExportador pdf;

    public RelatorioExportService(UsuarioAtual atual, RelatorioService relatorios,
                                  CsvExportador csv, PdfExportador pdf) {
        this.atual = atual;
        this.relatorios = relatorios;
        this.csv = csv;
        this.pdf = pdf;
    }

    public ResponseEntity<StreamingResponseBody> exportarConstrutor(
            String formato, LocalDate de, LocalDate ate, List<UUID> ciclos,
            UUID servicoId, UUID clienteId, String agrupamento,
            List<String> metricas, String ordenarPor, String direcao) {
        RelatorioDtos.Resultado resultado = relatorios.construirExportacao(
                de, ate, ciclos, servicoId, clienteId, agrupamento,
                metricas, ordenarPor, direcao);
        validarLimite(resultado);
        return resposta(resultado, formato);
    }

    public ResponseEntity<StreamingResponseBody> exportarPredefinido(
            String codigo, String formato, LocalDate de, LocalDate ate,
            String agrupamento, String ordem, int dias) {
        RelatorioDtos.Resultado resultado = relatorios.predefinido(
                codigo, de, ate, agrupamento, ordem, dias);
        validarLimite(resultado);
        return resposta(resultado, formato);
    }

    public ResponseEntity<StreamingResponseBody> exportarClientes(
            String formato, String busca, String ordenarPor, String direcao) {
        List<RelatorioDtos.ClienteItem> clientes = relatorios.exportarClientes(
                busca, ordenarPor, direcao);
        RelatorioDtos.Resultado resultado = new RelatorioDtos.Resultado(
                "clientes", "Listagem de clientes", Map.of("busca", busca),
                List.of(
                        new RelatorioDtos.Coluna("nome", "Nome", RelatorioDtos.TipoColuna.TEXTO),
                        new RelatorioDtos.Coluna("atendimentos", "Atendimentos", RelatorioDtos.TipoColuna.INTEIRO),
                        new RelatorioDtos.Coluna("comissao", "Comissão gerada", RelatorioDtos.TipoColuna.MOEDA),
                        new RelatorioDtos.Coluna("ultimaVisita", "Última visita", RelatorioDtos.TipoColuna.DATA)),
                clientes.stream().map(c -> Map.<String, Object>of(
                        "nome", c.nome(),
                        "atendimentos", c.atendimentos(),
                        "comissao", c.comissao(),
                        "ultimaVisita", c.ultimaVisita() == null ? "" : c.ultimaVisita()))
                        .toList(),
                Map.of(), false, Instant.now());
        return resposta(resultado, formato);
    }

    private void validarLimite(RelatorioDtos.Resultado resultado) {
        if (resultado.truncado() || resultado.linhas().size() > 20000) {
            throw new ApiException(ErrorCode.RELATORIO_MUITO_GRANDE);
        }
    }

    private ResponseEntity<StreamingResponseBody> resposta(
            RelatorioDtos.Resultado resultado, String formato) {
        Exportador exportador;
        if ("csv".equalsIgnoreCase(formato)) {
            exportador = csv;
        } else if ("pdf".equalsIgnoreCase(formato)) {
            exportador = pdf;
        } else {
            throw new ApiException(ErrorCode.RELATORIO_INVALIDO);
        }

        log.info("exportacao relatorio usuario={} codigo={} formato={} linhas={}",
                atual.id(), resultado.codigo(), formato, resultado.linhas().size());

        StreamingResponseBody body = output -> {
            exportador.exportar(resultado, output);
            output.flush();
        };
        String codigo = resultado.codigo().replaceAll("[^A-Za-z0-9_-]", "-");
        String filename = "relatorio-" + codigo + "-"
                + LocalDate.now().format(DIA) + "." + exportador.extensao();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType(exportador.contentType()))
                .body(body);
    }
}
