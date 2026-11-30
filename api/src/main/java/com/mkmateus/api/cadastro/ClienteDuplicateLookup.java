package com.mkmateus.api.cadastro;

import com.mkmateus.api.cliente.ClienteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import java.util.UUID;

@Service
public class ClienteDuplicateLookup {
    private final ClienteRepository clientes;
    public ClienteDuplicateLookup(ClienteRepository clientes) { this.clientes = clientes; }
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    public CadastroDtos.ClienteItem buscar(UUID usuarioId, String normalizado) {
        return clientes.findByUsuarioIdAndNomeNormalizado(usuarioId, normalizado)
                .map(c -> new CadastroDtos.ClienteItem(c.getId(), c.getNome(), c.getNomeNormalizado(), c.getTelefone(), c.getObservacao(), c.isAtivo()))
                .orElse(null);
    }
}
