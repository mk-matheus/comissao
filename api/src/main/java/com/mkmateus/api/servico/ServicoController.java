package com.mkmateus.api.servico;

import com.mkmateus.api.cadastro.CadastroDtos;
import com.mkmateus.api.cadastro.CadastroService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/servicos")
public class ServicoController {
    private final CadastroService service;
    public ServicoController(CadastroService service) { this.service = service; }
    @GetMapping public CadastroDtos.Pagina<CadastroDtos.ServicoItem> listar(@RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "") String busca, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size) { return service.listarServicos(ativo, busca, page, size); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public CadastroDtos.ServicoItem criar(@Valid @RequestBody CadastroDtos.ServicoRequest body) { return service.criarServico(body); }
    @PutMapping("/{id}") public CadastroDtos.ServicoItem atualizar(@PathVariable UUID id, @Valid @RequestBody CadastroDtos.ServicoRequest body) { return service.atualizarServico(id, body); }
    @PatchMapping("/{id}/ativo") public CadastroDtos.ServicoItem ativo(@PathVariable UUID id, @Valid @RequestBody CadastroDtos.Ativo body) { return service.ativoServico(id, body.ativo()); }
}
