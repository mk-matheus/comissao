package com.mkmateus.api.auth;

import com.mkmateus.api.auth.email.EmailSender;
import com.mkmateus.api.common.config.AppProperties;
import com.mkmateus.api.common.erro.ApiException;
import com.mkmateus.api.common.erro.ErrorCode;
import com.mkmateus.api.common.tempo.TempoService;
import com.mkmateus.api.usuario.Usuario;
import com.mkmateus.api.usuario.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthService {
    private final UsuarioRepository usuarios;
    private final CodigoVerificacaoRepository codigos;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwtEncoder;
    private final AppProperties props;
    private final TempoService tempo;
    private final EmailDispatch emailDispatch;
    private final SecureRandom random = new SecureRandom();

    public AuthService(UsuarioRepository usuarios, CodigoVerificacaoRepository codigos, PasswordEncoder passwords,
                       JwtEncoder jwtEncoder, AppProperties props, TempoService tempo, EmailDispatch emailDispatch) {
        this.usuarios = usuarios; this.codigos = codigos; this.passwords = passwords;
        this.jwtEncoder = jwtEncoder; this.props = props; this.tempo = tempo; this.emailDispatch = emailDispatch;
    }

    @Transactional
    public void cadastrar(AuthDtos.Cadastro request) {
        String username = request.username().toLowerCase(Locale.ROOT);
        if (!username.matches("[a-z0-9._]{3,30}")) throw new ApiException(ErrorCode.VALIDACAO, "Username inválido.");
        String email = request.email().toLowerCase(Locale.ROOT);
        if (usuarios.existsByUsername(username)) throw new ApiException(ErrorCode.USERNAME_EM_USO);
        if (usuarios.existsByEmail(email)) throw new ApiException(ErrorCode.EMAIL_EM_USO);
        Usuario usuario = usuarios.save(new Usuario(request.nome().trim(), username, email, passwords.encode(request.senha()), null));
        emitirCodigo(usuario);
    }

    @Transactional(noRollbackFor = ApiException.class)
    public AuthDtos.Token verificar(AuthDtos.Verificacao request) {
        Usuario usuario = usuarios.findByEmail(request.email().toLowerCase(Locale.ROOT)).orElseThrow(() -> new ApiException(ErrorCode.CODIGO_INVALIDO));
        CodigoVerificacao codigo = codigos.findFirstByUsuarioIdAndTipoAndUsadoEmIsNullOrderByCriadoEmDesc(usuario.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL)
                .orElseThrow(() -> new ApiException(ErrorCode.CODIGO_INVALIDO));
        Instant now = tempo.agora();
        if (!now.isBefore(codigo.getExpiraEm())) throw new ApiException(ErrorCode.CODIGO_EXPIRADO);
        if (codigo.getTentativas() >= 5) throw new ApiException(ErrorCode.TENTATIVAS_EXCEDIDAS);
        if (!MessageDigest.isEqual(hash(request.codigo()).getBytes(StandardCharsets.US_ASCII), codigo.getCodigoHash().getBytes(StandardCharsets.US_ASCII))) {
            codigo.setTentativas((short) (codigo.getTentativas() + 1));
            if (codigo.getTentativas() >= 5) codigo.setUsadoEm(now);
            throw new ApiException(codigo.getTentativas() >= 5 ? ErrorCode.TENTATIVAS_EXCEDIDAS : ErrorCode.CODIGO_INVALIDO);
        }
        codigo.setUsadoEm(now); usuario.verificarEmail();
        return emitirToken(usuario);
    }

    @Transactional
    public void reenviar(AuthDtos.EmailRequest request) {
        usuarios.findByEmail(request.email().toLowerCase(Locale.ROOT)).filter(u -> !u.isEmailVerificado()).ifPresent(u -> {
            Instant agora = tempo.agora();
            if (codigos.countByUsuarioIdAndTipoAndCriadoEmAfter(u.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL, agora.minus(Duration.ofHours(1))) >= 5) return;
            boolean emCooldown = codigos.findFirstByUsuarioIdAndTipoAndUsadoEmIsNullOrderByCriadoEmDesc(u.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL)
                    .filter(c -> c.getCriadoEm() != null && c.getCriadoEm().isAfter(agora.minusSeconds(60))).isPresent();
            if (emCooldown) return;
            codigos.invalidarAtivos(u.getId(), TipoCodigoVerificacao.VERIFICACAO_EMAIL, agora);
            emitirCodigo(u);
        });
    }

    @Transactional(readOnly = true)
    public AuthDtos.Token login(AuthDtos.Login request) {
        String identificador = request.identificador().toLowerCase(Locale.ROOT);
        Usuario usuario = (identificador.contains("@") ? usuarios.findByEmail(identificador) : usuarios.findByUsername(identificador)).orElse(null);
        String hash = usuario == null ? "$2a$12$C6UzMDM.H6dfI/f/IKcEe.4Qv1qQ86GxYm9XKjK6G7k4L6uL3tQ6e" : usuario.getSenhaHash();
        if (usuario == null || hash == null || !passwords.matches(request.senha(), hash)) throw new ApiException(ErrorCode.CREDENCIAIS_INVALIDAS);
        if (!usuario.isEmailVerificado()) throw new ApiException(ErrorCode.EMAIL_NAO_VERIFICADO);
        return emitirToken(usuario);
    }

    @Transactional(readOnly = true)
    public boolean usernameDisponivel(String valor) {
        String username = valor.toLowerCase(Locale.ROOT);
        return username.matches("[a-z0-9._]{3,30}") && !usuarios.existsByUsername(username);
    }

    @Transactional(readOnly = true)
    public String sugerir(String nome) {
        String base = java.text.Normalizer.normalize(nome, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT).trim().replaceAll("[^a-z0-9]+", ".").replaceAll("^\\.|\\.$", "");
        base = base.isBlank() ? "usuario" : base.substring(0, Math.min(30, base.length()));
        if (base.length() < 3) base = (base + ".user").substring(0, 3);
        String candidato = base; int sufixo = 2;
        while (usuarios.existsByUsername(candidato)) {
            String fim = Integer.toString(sufixo++);
            candidato = base.substring(0, Math.min(base.length(), 30 - fim.length())) + fim;
        }
        return candidato;
    }

    private void emitirCodigo(Usuario usuario) {
        String valor = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        codigos.save(new CodigoVerificacao(usuario, TipoCodigoVerificacao.VERIFICACAO_EMAIL, hash(valor), tempo.agora().plus(Duration.ofMinutes(15))));
        emailDispatch.enviarCodigo(usuario.getEmail(), valor);
    }

    private String hash(String codigo) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(props.codePepper().getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(codigo.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) { throw new IllegalStateException(e); }
    }

    private AuthDtos.Token emitirToken(Usuario usuario) {
        Instant issued = tempo.agora(); Instant expires = issued.plus(Duration.ofMinutes(15));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject(usuario.getId().toString()).issuedAt(issued).expiresAt(expires)
                .id(java.util.UUID.randomUUID().toString()).build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return new AuthDtos.Token(jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue(), expires);
    }
}
