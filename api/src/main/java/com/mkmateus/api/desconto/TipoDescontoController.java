package com.mkmateus.api.desconto;

import com.mkmateus.api.cadastro.CadastroDtos;
import com.mkmateus.api.cadastro.CadastroService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/tipos-desconto")
public class TipoDescontoController {
    private final CadastroService service;
    public TipoDescontoController(CadastroService service) { this.service = service; }
    @GetMapping public CadastroDtos.Pagina<CadastroDtos.TipoDescontoItem> listar(@RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "") String busca, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size) { return service.listarTipos(ativo, busca, page, size); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public CadastroDtos.TipoDescontoItem criar(@Valid @RequestBody CadastroDtos.TipoDescontoRequest body) { return service.criarTipo(body); }
    @PutMapping("/{id}") public CadastroDtos.TipoDescontoItem atualizar(@PathVariable UUID id, @Valid @RequestBody CadastroDtos.TipoDescontoRequest body) { return service.atualizarTipo(id, body); }
    @PatchMapping("/{id}/ativo") public CadastroDtos.TipoDescontoItem ativo(@PathVariable UUID id, @Valid @RequestBody CadastroDtos.Ativo body) { return service.ativoTipo(id, body.ativo()); }
}
