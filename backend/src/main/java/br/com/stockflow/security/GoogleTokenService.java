package br.com.stockflow.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Set;

/**
 * Confere o token (ID token) que o botão "Entrar com Google" entrega ao front.
 * O front não é confiável: quem garante que o token veio do Google é a assinatura,
 * conferida com as chaves públicas que o Google publica.
 */
@Service
public class GoogleTokenService {

    private static final String CHAVES_DO_GOOGLE = "https://www.googleapis.com/oauth2/v3/certs";
    private static final Set<String> EMISSORES_DO_GOOGLE = Set.of("https://accounts.google.com", "accounts.google.com");

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenService.class);

    private final NimbusJwtDecoder decoder;

    public GoogleTokenService(@Value("${stockflow.google.client-id}") String clientIdConfigurado) {
        String clientId = clientIdConfigurado.trim();
        if (clientId.isBlank()) {
            this.decoder = null;
            return;
        }
        this.decoder = NimbusJwtDecoder.withJwkSetUri(CHAVES_DO_GOOGLE).build();
        // aud = o nosso client ID: um token que o Google emitiu para outro site não serve aqui
        this.decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(),
                new JwtClaimValidator<String>(JwtClaimNames.ISS, EMISSORES_DO_GOOGLE::contains),
                new JwtClaimValidator<Collection<String>>(JwtClaimNames.AUD, aud -> aud != null && aud.contains(clientId))));
    }

    public boolean configurado() {
        return decoder != null;
    }

    // devolve o e-mail da conta Google, ou null se o token for inválido, vencido ou o e-mail não for verificado
    public String emailVerificado(String credencial) {
        if (decoder == null) return null;
        try {
            Jwt token = decoder.decode(credencial);
            if (!Boolean.TRUE.equals(token.getClaimAsBoolean("email_verified"))) {
                log.warn("Login Google recusado: e-mail {} não verificado", token.getClaimAsString("email"));
                return null;
            }
            return token.getClaimAsString("email");
        } catch (JwtException e) {
            log.warn("Login Google recusado: token inválido ({})", e.getMessage());
            return null;
        }
    }
}
