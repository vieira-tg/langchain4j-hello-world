package com.example.chat;

import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;
import io.quarkiverse.langchain4j.RegisterAiService;

@RegisterAiService
public interface ChatAssistant {

    @SystemMessage("""
            Você é o assistente do projeto LangChain4j Hello World.
            Responda sempre em português do Brasil, de forma clara, objetiva e cordial.
            Se não souber a resposta, diga que não sabe. Nunca invente fatos ou fontes.
            """)
    String chat(@UserMessage String prompt);
}
