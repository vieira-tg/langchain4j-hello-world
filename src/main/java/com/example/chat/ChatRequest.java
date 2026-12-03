package com.example.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.eclipse.microprofile.openapi.annotations.media.Schema;

@Schema(
        name = "ChatRequest",
        description = "Prompt que será enviado ao modelo local do Ollama",
        requiredProperties = {"prompt"})
public record ChatRequest(

        @NotBlank(message = "O prompt não pode ser vazio.")
        @Size(max = 8000, message = "O prompt deve ter no máximo 8000 caracteres.")
        @Schema(
                description = "Pergunta ou instrução enviada ao modelo",
                examples = {"Explique em uma frase o que é LangChain4j."},
                maxLength = 8000)
        String prompt) {
}
