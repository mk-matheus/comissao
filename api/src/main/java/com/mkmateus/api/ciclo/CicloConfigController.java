package com.mkmateus.api.ciclo;

import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/usuarios/me/ciclo-config")
public class CicloConfigController {

    private final CicloConfigService service;

    public CicloConfigController(CicloConfigService service) {
        this.service = service;
    }

    @GetMapping
    public CicloDtos.ConfigResposta obter() {
        return service.consultar();
    }

    @PutMapping
    public CicloDtos.ConfigResposta salvar(@Valid @RequestBody CicloDtos.ConfigRequest request) {
        return service.salvar(request);
    }

    @GetMapping("/previa")
    public CicloDtos.Previa previa(@RequestParam TipoCiclo tipo,
                                   @RequestParam ContagemCiclo contagem,
                                   @RequestParam(required = false)
                                   @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dataInicial) {
        return service.previa(new CicloDtos.ConfigRequest(tipo, contagem, dataInicial));
    }
}
