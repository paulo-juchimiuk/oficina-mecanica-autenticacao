package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.TokenDeCliente;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Token JWT do cliente")
class TokenJwtDeClienteTest {

    private static final String SEGREDO = "segredo-de-teste-da-autenticacao-com-mais-de-trinta-e-dois-bytes";
    private static final SecretKey CHAVE = Keys.hmacShaKeyFor(SEGREDO.getBytes(StandardCharsets.UTF_8));
    private static final Instant AGORA = Instant.parse("2026-12-15T16:00:00Z");
    private static final Duration VALIDADE = Duration.ofMinutes(60);
    private static final Documento DOCUMENTO = new Documento("10433218100");

    private final TokenJwtDeCliente tokens = new TokenJwtDeCliente(() -> SEGREDO, VALIDADE, relogioEm(AGORA));

    @Test
    @DisplayName("deve emitir HS256 com emissor, documento no sub, perfil CLIENTE e validade de 60 minutos")
    void deveEmitirComAsReivindicacoesDoCliente() {
        TokenDeCliente token = tokens.emitir(DOCUMENTO);

        Claims reivindicacoes = Jwts.parser().verifyWith(CHAVE).clock(() -> Date.from(AGORA)).build()
                .parseSignedClaims(token.valor()).getPayload();
        assertThat(reivindicacoes.getIssuer()).isEqualTo("oficina-mecanica-autenticacao");
        assertThat(reivindicacoes.getSubject()).isEqualTo("10433218100");
        assertThat(reivindicacoes.get("perfil", String.class)).isEqualTo("CLIENTE");
        assertThat(reivindicacoes.getIssuedAt().toInstant()).isEqualTo(AGORA);
        assertThat(reivindicacoes.getExpiration().toInstant()).isEqualTo(AGORA.plus(VALIDADE));
        assertThat(token.expiraEm()).isEqualTo(AGORA.plus(VALIDADE));
    }

    @Test
    @DisplayName("deve aceitar o token que ela mesma emitiu, dentro da validade")
    void deveAceitarTokenProprioValido() {
        assertThat(tokens.valido(tokens.emitir(DOCUMENTO).valor())).isTrue();
    }

    @Test
    @DisplayName("deve recusar o token expirado")
    void deveRecusarTokenExpirado() {
        String token = tokens.emitir(DOCUMENTO).valor();
        TokenJwtDeCliente umaHoraDepois = new TokenJwtDeCliente(() -> SEGREDO, VALIDADE, relogioEm(AGORA.plus(VALIDADE).plusSeconds(1)));

        assertThat(umaHoraDepois.valido(token)).isFalse();
    }

    @Test
    @DisplayName("deve recusar o token assinado com outro segredo")
    void deveRecusarTokenDeOutroSegredo() {
        TokenJwtDeCliente outroSegredo = new TokenJwtDeCliente(() -> SEGREDO.replace('a', 'b'), VALIDADE, relogioEm(AGORA));

        assertThat(tokens.valido(outroSegredo.emitir(DOCUMENTO).valor())).isFalse();
    }

    @Test
    @DisplayName("deve recusar o token de funcionario, de outro emissor, mesmo com a mesma chave")
    void deveRecusarTokenDeOutroEmissor() {
        String deFuncionario = Jwts.builder().issuer("oficina-mecanica-api").subject("admin")
                .claim("perfil", "ADMINISTRADOR").expiration(Date.from(AGORA.plus(VALIDADE)))
                .signWith(CHAVE, Jwts.SIG.HS256).compact();

        assertThat(tokens.valido(deFuncionario)).isFalse();
    }

    @Test
    @DisplayName("deve recusar o token do emissor certo sem o perfil CLIENTE")
    void deveRecusarTokenSemPerfilCliente() {
        String semPerfil = Jwts.builder().issuer("oficina-mecanica-autenticacao").subject("10433218100")
                .claim("perfil", "ADMINISTRADOR").expiration(Date.from(AGORA.plus(VALIDADE)))
                .signWith(CHAVE, Jwts.SIG.HS256).compact();

        assertThat(tokens.valido(semPerfil)).isFalse();
    }

    @Test
    @DisplayName("deve recusar o token sem assinatura")
    void deveRecusarTokenSemAssinatura() {
        String semAssinatura = Jwts.builder().issuer("oficina-mecanica-autenticacao").subject("10433218100")
                .claim("perfil", "CLIENTE").expiration(Date.from(AGORA.plus(VALIDADE))).compact();

        assertThat(tokens.valido(semAssinatura)).isFalse();
    }

    @Test
    @DisplayName("deve recusar o que nao e token")
    void deveRecusarTextoQualquer() {
        assertThat(tokens.valido("nao-e-um-token")).isFalse();
        assertThat(tokens.valido("")).isFalse();
    }

    private static Clock relogioEm(Instant instante) {
        return Clock.fixed(instante, ZoneOffset.UTC);
    }
}
