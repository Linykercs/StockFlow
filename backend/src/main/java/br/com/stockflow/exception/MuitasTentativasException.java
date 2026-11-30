package br.com.stockflow.exception;

// Login travado por excesso de tentativas erradas. Volta 429.
public class MuitasTentativasException extends RuntimeException {

    public MuitasTentativasException(String mensagem) {
        super(mensagem);
    }
}
