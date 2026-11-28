package com.example.chat;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

import dev.langchain4j.exception.AuthenticationException;
import dev.langchain4j.exception.HttpException;
import dev.langchain4j.exception.InternalServerException;
import dev.langchain4j.exception.InvalidRequestException;
import dev.langchain4j.exception.ModelNotFoundException;
import dev.langchain4j.exception.RateLimitException;
import dev.langchain4j.exception.TimeoutException;
import dev.langchain4j.exception.UnresolvedModelServerException;
import jakarta.ws.rs.ProcessingException;
import jakarta.ws.rs.core.Response;
import java.net.ConnectException;
import java.net.UnknownHostException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class OllamaExceptionMapperTest {

    private OllamaExceptionMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new OllamaExceptionMapper();
        mapper.baseUrl = "http://localhost:11434";
        mapper.model = "gpt-oss:120b-cloud";
    }

    @Test
    void shouldMapConnectionFailureTo503() {
        Response response = mapper.mapProcessingException(
                new ProcessingException(new ConnectException("Connection refused")));

        assertError(response, 503, "ollama_unavailable");
    }

    @Test
    void shouldMapUnknownProcessingFailureTo502() {
        Response response = mapper.mapProcessingException(new ProcessingException("falha inesperada"));

        assertError(response, 502, "ollama_error");
    }

    @Test
    void shouldMapAuthenticationFailureTo502() {
        Response response = mapper.mapAuthenticationException(new AuthenticationException("unauthorized"));

        assertError(response, 502, "ollama_unauthorized");
    }

    @Test
    void shouldMap401ToUnauthorized() {
        Response response = mapper.mapAuthenticationException(
                new AuthenticationException(new HttpException(401, "unauthorized")));

        assertError(response, 502, "ollama_unauthorized");
    }

    @Test
    void shouldMap403ToForbidden() {
        Response response = mapper.mapAuthenticationException(
                new AuthenticationException(new HttpException(403, "forbidden")));

        assertError(response, 502, "ollama_forbidden");
    }

    @Test
    void shouldMapMissingModelTo502() {
        Response response = mapper.mapModelNotFoundException(new ModelNotFoundException("not found"));

        assertError(response, 502, "ollama_model_not_found");
    }

    @Test
    void shouldMapInvalidRequestTo400() {
        Response response = mapper.mapInvalidRequestException(new InvalidRequestException("bad request"));

        assertError(response, 400, "ollama_invalid_request");
    }

    @Test
    void shouldMapRateLimitTo429() {
        Response response = mapper.mapRateLimitException(new RateLimitException("too many requests"));

        assertError(response, 429, "ollama_rate_limited");
    }

    @Test
    void shouldMapTimeoutTo504() {
        Response response = mapper.mapTimeoutException(new TimeoutException("timeout"));

        assertError(response, 504, "ollama_timeout");
    }

    @Test
    void shouldMapUnknownHostTo503() {
        Response response = mapper.mapProcessingException(
                new ProcessingException(new UnknownHostException("unknown host")));

        assertError(response, 503, "ollama_unavailable");
    }

    @Test
    void shouldMapUnresolvedModelServerTo503() {
        Response response = mapper.mapUnresolvedModelServerException(
                new UnresolvedModelServerException("unresolved"));

        assertError(response, 503, "ollama_unavailable");
    }

    @Test
    void shouldMapInternalServerErrorTo502() {
        Response response = mapper.mapInternalServerException(new InternalServerException("internal error"));

        assertError(response, 502, "ollama_error");
    }

    private static void assertError(Response response, int expectedStatus, String expectedCode) {
        assertEquals(expectedStatus, response.getStatus());
        ApiError error = assertInstanceOf(ApiError.class, response.getEntity());
        assertEquals(expectedCode, error.error());
    }
}
