package br.com.stockflow.security;

import br.com.stockflow.exception.MuitasTentativasException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

// Trava o login depois de 5 erros seguidos na mesma conta, por 15 minutos.
// Sem isso dava para chutar senhas, e o código de 6 dígitos cai em força bruta (são só 1 milhão de combinações).
// Fica em memória porque o backend roda numa instância só; reiniciar o servidor zera as contagens.
@Component
public class LimiteTentativas {

    private static final int MAXIMO_ERROS = 5;
    private static final Duration JANELA = Duration.ofMinutes(15);
    private static final int LIMPAR_ACIMA_DE = 10_000;

    private record Registro(int erros, Instant inicio) {
        boolean vencido() {
            return inicio.plus(JANELA).isBefore(Instant.now());
        }
    }

    private final Map<String, Registro> registros = new ConcurrentHashMap<>();

    public void verificar(String chave) {
        Registro registro = registros.get(chave);
        if (registro == null) return;
        if (registro.vencido()) {
            registros.remove(chave);
            return;
        }
        if (registro.erros() >= MAXIMO_ERROS) {
            throw new MuitasTentativasException("Muitas tentativas erradas. Aguarde 15 minutos e tente de novo.");
        }
    }

    public void registrarErro(String chave) {
        if (registros.size() > LIMPAR_ACIMA_DE) {
            registros.values().removeIf(Registro::vencido);
        }
        registros.compute(chave, (k, atual) -> atual == null || atual.vencido()
                ? new Registro(1, Instant.now())
                : new Registro(atual.erros() + 1, atual.inicio()));
    }

    public void limpar(String chave) {
        registros.remove(chave);
    }
}
