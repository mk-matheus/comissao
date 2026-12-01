package com.mkmateus.api.relatorio;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/relatorios")
public class RelatorioController {
    private final RelatorioService service;

    public RelatorioController(RelatorioService service) {
        this.service = service;
    }

    @GetMapping
    public RelatorioDtos.Resultado construir(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) List<UUID> cicloId,
            @RequestParam(required = false) UUID servicoId,
            @RequestParam(required = false) UUID clienteId,
            @RequestParam(required = false) String agrupamento,
            @RequestParam(required = false) List<String> metrica,
            @RequestParam(required = false) String ordenarPor,
            @RequestParam(defaultValue = "desc") String direcao,
            @RequestParam(defaultValue = "500") int limite) {
        return service.construir(de, ate, cicloId, servicoId, clienteId, agrupamento,
                metrica, ordenarPor, direcao, limite);
    }

    @GetMapping("/predefinidos/{codigo}")
    public RelatorioDtos.Resultado predefinido(
            @PathVariable String codigo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) String agrupamento,
            @RequestParam(required = false) String ordem,
            @RequestParam(defaultValue = "30") int dias) {
        return service.predefinido(codigo, de, ate, agrupamento, ordem, dias);
    }

    @GetMapping("/clientes")
    public RelatorioDtos.ClientePagina clientes(
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(defaultValue = "nome") String ordenarPor,
            @RequestParam(defaultValue = "asc") String direcao,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.clientes(busca, ordenarPor, direcao, page, size);
    }
}
