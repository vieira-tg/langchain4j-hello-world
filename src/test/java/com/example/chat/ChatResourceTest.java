package com.example.chat;

import static io.restassured.RestAssured.given;
import static org.hamcrest.Matchers.is;
import static org.mockito.Mockito.when;

import io.quarkus.test.InjectMock;
import io.quarkus.test.junit.QuarkusTest;
import jakarta.ws.rs.core.MediaType;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ChatResourceTest {

    @InjectMock
    ChatAssistant assistant;

    @Test
    void shouldReturnTheAnswerProducedByTheAssistant() {
        when(assistant.chat("O que e Quarkus?")).thenReturn("Quarkus e um framework Java.");

        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"prompt":"O que e Quarkus?"}
                        """)
                .when()
                .post("/api/chat")
                .then()
                .statusCode(200)
                .body("answer", is("Quarkus e um framework Java."))
                .body("model", is("gpt-oss:120b-cloud"));
    }

    @Test
    void shouldRejectBlankPrompt() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body("""
                        {"prompt":"   "}
                        """)
                .when()
                .post("/api/chat")
                .then()
                .statusCode(400);
    }

    @Test
    void shouldRejectMissingPrompt() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{}")
                .when()
                .post("/api/chat")
                .then()
                .statusCode(400);
    }

    @Test
    void shouldRejectMissingBody() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .when()
                .post("/api/chat")
                .then()
                .statusCode(400);
    }

    @Test
    void shouldRejectPromptLongerThan8000Characters() {
        given()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"prompt\":\"" + "a".repeat(8001) + "\"}")
                .when()
                .post("/api/chat")
                .then()
                .statusCode(400);
    }

    @Test
    void shouldExposeOpenApiDocument() {
        given()
                .when()
                .get("/q/openapi")
                .then()
                .statusCode(200)
                .body(org.hamcrest.Matchers.containsString("/api/chat"));
    }
}
