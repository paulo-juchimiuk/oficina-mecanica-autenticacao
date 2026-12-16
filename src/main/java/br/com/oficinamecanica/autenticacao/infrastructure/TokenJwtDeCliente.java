package br.com.oficinamecanica.autenticacao.infrastructure;

import br.com.oficinamecanica.autenticacao.application.EmissorDeToken;
import br.com.oficinamecanica.autenticacao.application.TokenDeCliente;
import br.com.oficinamecanica.autenticacao.application.VerificadorDeToken;
import br.com.oficinamecanica.autenticacao.domain.Documento;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.function.Supplier;

public class TokenJwtDeCliente implements EmissorDeToken, VerificadorDeToken {

    static final String EMISSOR = "oficina-mecanica-autenticacao";
    static final String CLAIM_PERFIL = "perfil";
    static final String PERFIL_CLIENTE = "CLIENTE";

    private final Supplier<String> segredo;
    private final Duration validade;
    private final Clock relogio;
    private volatile SecretKey chave;

    public TokenJwtDeCliente(Supplier<String> segredo, Duration validade, Clock relogio) {
        this.segredo = segredo;
        this.validade = validade;
        this.relogio = relogio;
    }

    @Override
    public TokenDeCliente emitir(Documento documento) {
        Instant agora = relogio.instant();
        Instant expiraEm = agora.plus(validade);
        String valor = Jwts.builder()
                .issuer(EMISSOR)
                .subject(documento.numero())
                .claim(CLAIM_PERFIL, PERFIL_CLIENTE)
                .issuedAt(Date.from(agora))
                .expiration(Date.from(expiraEm))
                .signWith(chave(), Jwts.SIG.HS256)
                .compact();
        return new TokenDeCliente(valor, expiraEm);
    }

    @Override
    public boolean valido(String token) {
        try {
            Jwts.parser()
                    .verifyWith(chave())
                    .requireIssuer(EMISSOR)
                    .require(CLAIM_PERFIL, PERFIL_CLIENTE)
                    .clock(() -> Date.from(relogio.instant()))
                    .build()
                    .parseSignedClaims(token);
            return true;
        } catch (JwtException | IllegalArgumentException tokenRecusado) {
            return false;
        }
    }

    private SecretKey chave() {
        if (chave == null) {
            chave = Keys.hmacShaKeyFor(segredo.get().getBytes(StandardCharsets.UTF_8));
        }
        return chave;
    }
}
