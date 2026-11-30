package br.com.stockflow.service;

import br.com.stockflow.domain.entity.Usuario;
import br.com.stockflow.dto.request.ConfirmarMfaRequest;
import br.com.stockflow.dto.request.LoginGoogleRequest;
import br.com.stockflow.dto.request.LoginRequest;
import br.com.stockflow.dto.response.LoginDesafioResponse;
import br.com.stockflow.dto.response.LoginResponse;
import br.com.stockflow.dto.response.UsuarioResponse;
import br.com.stockflow.exception.NaoAutorizadoException;
import br.com.stockflow.exception.RegraNegocioException;
import br.com.stockflow.repository.UsuarioRepository;
import br.com.stockflow.security.GoogleTokenService;
import br.com.stockflow.security.JwtService;
import br.com.stockflow.security.LimiteTentativas;
import br.com.stockflow.security.TotpService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final Logger log = LoggerFactory.getLogger(AuthService.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TotpService totpService;
    private final GoogleTokenService googleTokenService;
    private final LimiteTentativas limiteTentativas;

    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
                        JwtService jwtService, TotpService totpService,
                        GoogleTokenService googleTokenService, LimiteTentativas limiteTentativas) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.totpService = totpService;
        this.googleTokenService = googleTokenService;
        this.limiteTentativas = limiteTentativas;
    }

    // 1ª etapa: confere e-mail e senha. A autenticação só termina na 2ª etapa, com o código do autenticador.
    @Transactional
    public LoginDesafioResponse login(LoginRequest dados) {
        String email = dados.email().trim();
        String chave = "login:" + email.toLowerCase();
        limiteTentativas.verificar(chave);

        // mesma mensagem para e-mail inexistente, senha errada e usuário inativo,
        // para não revelar quais e-mails existem no sistema
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email)
                .filter(Usuario::isAtivo)
                .filter(u -> passwordEncoder.matches(dados.senha(), u.getSenhaHash()))
                .orElse(null);
        if (usuario == null) {
            limiteTentativas.registrarErro(chave);
            throw new NaoAutorizadoException("E-mail ou senha inválidos.");
        }

        limiteTentativas.limpar(chave);
        return desafioDoAutenticador(usuario);
    }

    // 1ª etapa pelo Google: só entra quem já foi cadastrado pelo administrador com o mesmo e-mail.
    // Uma conta Google qualquer não cria usuário. O código do autenticador continua obrigatório.
    @Transactional
    public LoginDesafioResponse loginGoogle(LoginGoogleRequest dados) {
        if (!googleTokenService.configurado()) {
            throw new RegraNegocioException("O login com Google não está configurado neste servidor.");
        }
        String email = googleTokenService.emailVerificado(dados.credencial());
        Usuario usuario = email == null ? null : usuarioRepository.findByEmailIgnoreCase(email)
                .filter(Usuario::isAtivo)
                .orElse(null);
        if (usuario == null) {
            if (email != null) log.warn("Login Google recusado: {} não está cadastrado ou está inativo", email);
            throw new NaoAutorizadoException("Esta conta Google não tem acesso ao StockFlow. Peça ao administrador para cadastrar seu e-mail.");
        }
        return desafioDoAutenticador(usuario);
    }

    // 2ª etapa: confere o código de 6 dígitos do autenticador e só aí devolve o token de acesso de verdade
    @Transactional
    public LoginResponse confirmarMfa(ConfirmarMfaRequest dados) {
        Long usuarioId = jwtService.lerUsuarioIdMfaPendente(dados.loginToken());
        if (usuarioId == null) {
            throw new NaoAutorizadoException("Código inválido ou login vencido. Faça login novamente.");
        }
        String chave = "mfa:" + usuarioId;
        limiteTentativas.verificar(chave);

        Usuario usuario = usuarioRepository.findById(usuarioId).filter(Usuario::isAtivo).orElse(null);
        Long passo = usuario == null || usuario.getMfaSecret() == null
                ? null
                : totpService.passoDoCodigo(usuario.getMfaSecret(), dados.codigo());
        // código já usado (mesmo passo ou anterior) não vale de novo
        boolean jaUsado = passo != null && usuario.getMfaUltimoPasso() != null && passo <= usuario.getMfaUltimoPasso();

        if (passo == null || jaUsado) {
            if (usuario != null) {
                log.warn("Código do autenticador recusado: usuário {}, mfaAtivo={}, temChave={}, jaUsado={}, desvio em passos de 30s={}",
                        usuario.getId(), usuario.isMfaAtivo(), usuario.getMfaSecret() != null, jaUsado,
                        usuario.getMfaSecret() == null ? null : totpService.desvioDoCodigo(usuario.getMfaSecret(), dados.codigo()));
            }
            limiteTentativas.registrarErro(chave);
            throw new NaoAutorizadoException("Código inválido ou login vencido. Faça login novamente.");
        }

        limiteTentativas.limpar(chave);
        usuario.setMfaUltimoPasso(passo);
        usuario.setMfaAtivo(true);
        return new LoginResponse(jwtService.gerarToken(usuario), UsuarioResponse.de(usuario));
    }

    private LoginDesafioResponse desafioDoAutenticador(Usuario usuario) {
        String loginToken = jwtService.gerarTokenMfaPendente(usuario);

        if (!usuario.isMfaAtivo()) {
            // 1ª configuração: gera um segredo novo (só fica ativo quando o código for confirmado)
            String segredo = totpService.gerarSegredo();
            usuario.setMfaSecret(segredo);
            return LoginDesafioResponse.configurarMfa(loginToken, totpService.gerarUriOtpAuth(segredo, usuario.getEmail()));
        }

        return LoginDesafioResponse.informarCodigo(loginToken);
    }
}
