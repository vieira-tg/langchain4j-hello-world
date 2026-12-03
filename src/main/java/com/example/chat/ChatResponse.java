package com.example.chat;

import org.eclipse.microprofile.openapi.annotations.media.Schema;

@Schema(name = "ChatResponse", description = "Resposta gerada pelo modelo Ollama")
public record ChatResponse(

        @Schema(
                description = "Resposta textual gerada pelo modelo",
                examples = {"LangChain4j é um framework Java para integrar aplicações a modelos de linguagem."})
        String answer,

        @Schema(
                description = "Modelo Ollama configurado na aplicação",
                examples = {"llama3.2:1b"})
        String model) {
}
