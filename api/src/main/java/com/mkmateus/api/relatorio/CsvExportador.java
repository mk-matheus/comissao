package com.mkmateus.api.relatorio;

import org.springframework.stereotype.Component;

import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

@Component
public class CsvExportador implements Exportador {
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    @Override
    public void exportar(RelatorioDtos.Resultado resultado, OutputStream output) {
        try (Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8)) {
            writer.write('\ufeff');
            writer.write(String.join(";", resultado.colunas().stream()
                    .map(c -> escapar(c.rotulo())).toList()));
            writer.write('\n');
            for (Map<String, Object> linha : resultado.linhas()) {
                writer.write(String.join(";",
                        resultado.colunas().stream()
                                .map(coluna -> valor(linha.get(coluna.codigo()), coluna.tipo()))
                                .map(CsvExportador::escapar)
                                .toList()));
                writer.write('\n');
            }
            if (!resultado.totais().isEmpty()) {
                Map<String, Object> totais = new LinkedHashMap<>(resultado.totais());
                writer.write(String.join(";",
                        resultado.colunas().stream().map(coluna -> {
                            if (coluna == resultado.colunas().get(0)) {
                                return escapar("Total");
                            }
                            Object valor = totais.get(coluna.codigo());
                            return valor == null ? "" : escapar(valor(valor, coluna.tipo()));
                        }).toList()));
                writer.write('\n');
            }
            writer.flush();
        } catch (Exception ex) {
            throw new IllegalStateException("Falha ao gerar CSV", ex);
        }
    }

    private static String valor(Object valor, RelatorioDtos.TipoColuna tipo) {
        if (valor == null) {
            return "";
        }
        if (tipo == RelatorioDtos.TipoColuna.DATA && valor instanceof LocalDate data) {
            return DATA.format(data);
        }
        if (tipo == RelatorioDtos.TipoColuna.MOEDA) {
            return valor.toString().replace('.', ',');
        }
        return valor.toString();
    }

    private static String escapar(String valor) {
        String texto = valor == null ? "" : valor;
        if (!texto.isEmpty() && "=+-@".indexOf(texto.charAt(0)) >= 0) {
            texto = "'" + texto;
        }
        if (texto.contains(";") || texto.contains("\"") || texto.contains("\n")) {
            texto = "\"" + texto.replace("\"", "\"\"") + "\"";
        }
        return texto;
    }

    @Override
    public String contentType() {
        return "text/csv;charset=UTF-8";
    }

    @Override
    public String extensao() {
        return "csv";
    }
}
