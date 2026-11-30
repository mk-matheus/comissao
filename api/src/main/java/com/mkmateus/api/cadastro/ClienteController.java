package com.mkmateus.api.cadastro;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/clientes")
public class ClienteController {
    private final CadastroService service;
    public ClienteController(CadastroService service) { this.service = service; }
    @GetMapping public CadastroDtos.Pagina<CadastroDtos.ClienteItem> listar(@RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "") String busca, @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) int size) { return service.listarClientes(ativo, busca, page, size); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED) public CadastroDtos.ClienteItem criar(@Valid @RequestBody CadastroDtos.ClienteRequest body) { return service.criarCliente(body); }
    @PutMapping("/{id}") public CadastroDtos.ClienteItem atualizar(@PathVariable UUID id, @Valid @RequestBody CadastroDtos.ClienteRequest body) { return service.atualizarCliente(id, body); }
    @PatchMapping("/{id}/ativo") public CadastroDtos.ClienteItem ativo(@PathVariable UUID id, @Valid @RequestBody CadastroDtos.Ativo body) { return service.ativoCliente(id, body.ativo()); }
}
