package com.mkmateus.api.ciclo;

import com.mkmateus.api.cadastro.CadastroDtos;
import jakarta.validation.constraints.Min;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ciclos")
public class CicloController {

    private final CicloService service;

    public CicloController(CicloService service) {
        this.service = service;
    }

    @GetMapping
    public CadastroDtos.Pagina<CicloDtos.Resumo> listar(@RequestParam(required = false) StatusCiclo status,
                                                        @RequestParam(defaultValue = "0") @Min(0) int page,
                                                        @RequestParam(defaultValue = "20") @Min(1) int size) {
        return service.listar(status, page, size);
    }

    @GetMapping("/atual")
    public CicloDtos.Resumo atual() {
        return service.atual();
    }

    @GetMapping("/{id}")
    public CicloDtos.Resumo obter(@PathVariable UUID id) {
        return service.obter(id);
    }
}
