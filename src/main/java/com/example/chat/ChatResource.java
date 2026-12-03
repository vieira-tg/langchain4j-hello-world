package com.example.chat;

import jakarta.inject.Inject;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.media.Content;
import org.eclipse.microprofile.openapi.annotations.media.Schema;
import org.eclipse.microprofile.openapi.annotations.responses.APIResponse;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/api/chat")
@Consumes(MediaType.APPLICATION_JSON)
@Produces(MediaType.APPLICATION_JSON)
@Tag(name = "Chat", description = "Envio de prompts para um modelo local do Ollama")
public class ChatResource {

    @Inject
    ChatAssistant assistant;

    @ConfigProperty(name = "quarkus.langchain4j.ollama.chat-model.model-id")
    String model;

    @POST
    @Operation(
            summary = "Envia um prompt para o modelo",
            description = "Chama o modelo Ollama configurado e retorna o texto gerado. "
                    + "Cada chamada é independente e não mantém memória entre requisições.")
    @APIResponse(
            responseCode = "200",
            description = "Resposta gerada com sucesso",
            content = @Content(schema = @Schema(implementation = ChatResponse.class)))
    @APIResponse(responseCode = "400", description = "Prompt ausente, vazio ou maior que 8000 caracteres")
    @APIResponse(
            responseCode = "429",
            description = "Limite de requisições do Ollama atingido",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @APIResponse(
            responseCode = "502",
            description = "Ollama sem autenticação/autorização, modelo inexistente ou erro interno",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @APIResponse(
            responseCode = "503",
            description = "Daemon do Ollama inacessível ou host não resolvido",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    @APIResponse(
            responseCode = "504",
            description = "Tempo limite esgotado ao chamar o Ollama",
            content = @Content(schema = @Schema(implementation = ApiError.class)))
    public ChatResponse chat(@Valid @NotNull ChatRequest request) {
        String answer = assistant.chat(request.prompt());
        return new ChatResponse(answer, model);
    }
}
