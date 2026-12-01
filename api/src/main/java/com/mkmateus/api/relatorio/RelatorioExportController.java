package com.mkmateus.api.relatorio;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/relatorios")
public class RelatorioExportController {
    private final RelatorioExportService service;

    public RelatorioExportController(RelatorioExportService service) {
        this.service = service;
    }

    @GetMapping("/exportar")
    public ResponseEntity<StreamingResponseBody> exportar(
            @RequestParam String formato,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) List<UUID> cicloId,
            @RequestParam(required = false) UUID servicoId,
            @RequestParam(required = false) UUID clienteId,
            @RequestParam(required = false) String agrupamento,
            @RequestParam(required = false) List<String> metrica,
            @RequestParam(required = false) String ordenarPor,
            @RequestParam(defaultValue = "desc") String direcao) {
        return service.exportarConstrutor(formato, de, ate, cicloId, servicoId, clienteId,
                agrupamento, metrica, ordenarPor, direcao);
    }

    @GetMapping("/predefinidos/{codigo}/exportar")
    public ResponseEntity<StreamingResponseBody> exportarPredefinido(
            @PathVariable String codigo,
            @RequestParam String formato,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) String agrupamento,
            @RequestParam(required = false) String ordem,
            @RequestParam(defaultValue = "30") int dias) {
        return service.exportarPredefinido(codigo, formato, de, ate, agrupamento, ordem, dias);
    }

    @GetMapping("/clientes/exportar")
    public ResponseEntity<StreamingResponseBody> exportarClientes(
            @RequestParam String formato,
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(defaultValue = "nome") String ordenarPor,
            @RequestParam(defaultValue = "asc") String direcao) {
        return service.exportarClientes(formato, busca, ordenarPor, direcao);
    }
}
