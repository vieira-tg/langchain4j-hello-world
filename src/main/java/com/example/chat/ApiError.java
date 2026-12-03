package com.example.chat;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

@Schema(name = "ApiError", description = "Erro retornado pela API")
public record ApiError(

        @Schema(description = "Código estável do erro", examples = {"ollama_unavailable"})
        String error,

        @Schema(description = "Mensagem legível com orientação de correção",
                examples = {"Não foi possível conectar ao Ollama em http://localhost:11434."})
        String message) {
}
