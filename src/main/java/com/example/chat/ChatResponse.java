package com.example.chat;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

/**
 * Resposta do endpoint de chat.
 *
 * @param answer resposta gerada pelo modelo
 * @param model  identificador do modelo configurado no momento da chamada
 */
@Schema(name = "ChatResponse", description = "Resposta gerada pelo modelo Ollama Cloud")
public record ChatResponse(

        @Schema(
                description = "Resposta textual gerada pelo modelo",
                examples = {"LangChain4j é um framework Java para integrar aplicações a modelos de linguagem."})
        String answer,

        @Schema(
                description = "Modelo Ollama configurado na aplicação",
                examples = {"gpt-oss:120b-cloud"})
        String model) {
}
