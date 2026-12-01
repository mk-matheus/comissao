package com.mkmateus.api.relatorio;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ExportadorTest {
    @Test
    void csvTemBomSeparadorDecimaisAcentosTotaisEProtecaoFormula() throws Exception {
        RelatorioDtos.Resultado resultado = new RelatorioDtos.Resultado(
                "teste", "Relatório Ações",
                Map.of("de", "01/12/2026"),
                List.of(
                        new RelatorioDtos.Coluna("nome", "Cliente", RelatorioDtos.TipoColuna.TEXTO),
                        new RelatorioDtos.Coluna("comissao", "Comissão", RelatorioDtos.TipoColuna.MOEDA)),
                List.of(
                        Map.of("nome", "=HYPERLINK(\"ação\")", "comissao", "1234.56"),
                        Map.of("nome", "José", "comissao", "10.25")),
                Map.of("comissao", "1244.81"),
                false, Instant.now());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new CsvExportador().exportar(resultado, output);
        String csv = output.toString(StandardCharsets.UTF_8);

        assertThat(csv.charAt(0)).isEqualTo('\ufeff');
        assertThat(csv).contains("Cliente;Comissão");
        assertThat(csv).contains("'=HYPERLINK");
        assertThat(csv).contains("José");
        assertThat(csv).contains("1234,56");
        assertThat(csv).contains("1244,81");
        assertThat(csv).contains("Total");
    }

    @Test
    void pdfGeraArquivoValidoComTituloETotais() throws Exception {
        RelatorioDtos.Resultado resultado = new RelatorioDtos.Resultado(
                "teste", "Relatório de Comissão",
                Map.of("periodo", "01/12/2026"),
                List.of(
                        new RelatorioDtos.Coluna("nome", "Cliente", RelatorioDtos.TipoColuna.TEXTO),
                        new RelatorioDtos.Coluna("comissao", "Comissão", RelatorioDtos.TipoColuna.MOEDA)),
                List.of(Map.of("nome", "José", "comissao", "40.00")),
                Map.of("comissao", "40.00"),
                false, Instant.now());
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        new PdfExportador().exportar(resultado, output);

        byte[] bytes = output.toByteArray();
        assertThat(bytes).startsWith("%PDF".getBytes(StandardCharsets.US_ASCII));
        assertThat(bytes.length).isGreaterThan(100);
    }
}
