package com.mkmateus.api.cadastro;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/usuarios/me")
public class UsuarioController {
    private final CadastroService service;
    public UsuarioController(CadastroService service) { this.service = service; }
    @GetMapping public CadastroDtos.Conta obter() { return service.conta(); }
    @PutMapping public CadastroDtos.Conta atualizar(@Valid @RequestBody CadastroDtos.AtualizarConta request) { return service.atualizarConta(request); }
}
