package com.mkmateus.api.lancamento;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/lancamentos")
public class LancamentoController {
    private final LancamentoService service;

    public LancamentoController(LancamentoService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public LancamentoDtos.Item criar(@Valid @RequestBody LancamentoDtos.LancamentoRequest body) {
        return service.criar(body);
    }

    @PutMapping("/{id}")
    public LancamentoDtos.Item editar(@PathVariable UUID id,
                                      @Valid @RequestBody LancamentoDtos.LancamentoEdicao body) {
        return service.editar(id, body);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable UUID id) {
        service.excluir(id);
    }

    @GetMapping("/{id}")
    public LancamentoDtos.Item obter(@PathVariable UUID id) {
        return service.obter(id);
    }

    @GetMapping
    public LancamentoDtos.Pagina<LancamentoDtos.Item> listar(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) UUID cicloId,
            @RequestParam(required = false) UUID servicoId,
            @RequestParam(required = false) UUID clienteId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size) {
        return service.listar(de, ate, cicloId, servicoId, clienteId, page, size);
    }
}
