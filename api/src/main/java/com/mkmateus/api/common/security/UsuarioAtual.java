package com.mkmateus.api.common.security;

import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;
import java.util.UUID;

@Component
public class UsuarioAtual {
    public UUID id() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (!(auth instanceof JwtAuthenticationToken jwt)) throw new ApiException(ErrorCode.NAO_AUTENTICADO);
        try { return UUID.fromString(jwt.getToken().getSubject()); }
        catch (IllegalArgumentException ex) { throw new ApiException(ErrorCode.NAO_AUTENTICADO); }
    }
}
