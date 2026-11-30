package br.com.stockflow.dto.request;

import jakarta.validation.constraints.NotBlank;

public record LoginGoogleRequest(@NotBlank(message = "informe o token do Google") String credencial) {
}
