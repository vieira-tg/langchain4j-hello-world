package com.example.chat;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;

/**
 * Servico de IA declarativo do LangChain4j.
 *
 * <p>O Quarkus gera a implementacao desta interface em tempo de build e a expoe
 * como um bean CDI. Como o escopo padrao e {@code @RequestScoped} e nao ha
 * {@code @MemoryId}, cada requisicao HTTP possui memoria isolada e efemera: o
 * endpoint e stateless, sem historico entre chamadas.</p>
 */
@RegisterAiService
public interface ChatAssistant {

    @SystemMessage("""
            Você é o assistente do projeto LangChain4j Hello World.
            Responda sempre em português do Brasil, de forma clara, objetiva e cordial.
            Se não souber a resposta, diga que não sabe. Nunca invente fatos ou fontes.
            """)
    String chat(@UserMessage String prompt);
}
